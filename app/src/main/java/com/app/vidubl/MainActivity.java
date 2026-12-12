package com.app.vidubl;

import android.Manifest;
import android.app.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.common.text.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.SeekParameters;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.ui.PlayerView;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

@UnstableApi
public final class MainActivity extends Activity implements Speech.Host {
    private static final int VIDEO=10,SUBTITLE=11,EXPORT=13,TV_MEDIA=14;
    private static final float DEFAULT_NARRATION_SPEED = 1.40f;
    private static final float DEFAULT_NARRATION_VOLUME = 1.15f;
    private static final float DEFAULT_MOVIE_VOLUME = 0.70f;
    private static final float DEFAULT_DUCK_VOLUME = 0.35f;
    private static final int BG=0xff101114, CARD=0xff1e2025, FG=0xfff4f4f5, MUTED=0xffb2b4bf;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private boolean voiceBusy;
    private VoiceModel playbackVoice = VoiceModel.GANJI;
    private final ExecutorService files=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LinearLayout root;
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView status,modelStatus;
    private Button subtitleButton;
    private Speech speech;
    private Uri movie, pendingMovie, settingsMovie;
    private String settingsMovieTitle;
    private long settingsMoviePosition;
    private byte[] exportData;
    private String movieTitle="",pendingTitle="",screen="";
    private CueGroup cues=CueGroup.EMPTY_TIME_ZERO;
    private long lastCueTime=Long.MIN_VALUE;
    private String lastCue="";
    private boolean destroyed;
    private boolean tvMode;
    private Button playerPlayButton;
    private int generation;
    private final SeekBurst seeks = new SeekBurst();
    private final Runnable commitSeek = this::applyQueuedSeek;
    private final Runnable healthTick = this::checkPlaybackHealth;
    private long lastPositionMs, lastProgressAt, recoveryPosition;
    private volatile long lastVideoFrameAt;
    private int recoveryCount;
    private boolean foreground;
    private boolean authenticated;
    private long cloudExpiryElapsed;
    private final java.util.Set<String> ownedVoices = new java.util.HashSet<>();
    private boolean authBusy;
    private Intent pendingVideoIntent;
    private boolean lastFailureReported;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        prefs=getSharedPreferences("vidubl",MODE_PRIVATE);
        UiModeManager mode = getSystemService(UiModeManager.class);
        tvMode = (mode != null && mode.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION)
            || getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
        speech=new Speech(this,ui,this);
        try { playbackVoice = VoiceModel.valueOf(prefs.getString("playbackVoice", "GANJI")); }
        catch (IllegalArgumentException ignored) { playbackVoice = VoiceModel.GANJI; }
        speech.select(voiceAllowed(playbackVoice) ? playbackVoice : VoiceModel.GANJI);
        if (BuildConfig.CLOUD_LOGIN_REQUIRED) checkCloudVersion(getIntent());
        else if (!openIntentVideo(getIntent())) showLibrary();
        speech.warm();
    }
    private int d(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int sp,int color){TextView t=new TextView(this);t.setText(tr(value));t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);return t;}
    private GradientDrawable panel(int color,int radius){GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(d(radius));bg.setStroke(d(1),0xff36383e);return bg;}
    private Button button(String value, Runnable action) {
        Button b = new Button(this);
        b.setText(tr(value)); b.setAllCaps(false); b.setTextColor(FG);
        b.setTextSize(tvMode ? 19 : 13);
        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused}, panel(0xff515d77, 12));
        background.addState(new int[]{android.R.attr.state_hovered}, panel(0xff393f4d, 12));
        background.addState(new int[]{}, panel(CARD, 12));
        b.setBackground(background);
        b.setMinWidth(d(52)); b.setMinimumHeight(d(tvMode ? 56 : 46));
        b.setPadding(d(9), 0, d(9), 0);
        b.setOnClickListener(v -> action.run());
        b.setFocusable(true);
        return b;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void add(LinearLayout parent,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=d(10);parent.addView(v,p);}
    private final int tvOpenFocusId = View.generateViewId();
    private final int tvSettingsFocusId = View.generateViewId();
    private void startScreen(String name,String title){
        setTheaterSystemBars(false);screen=name;generation++;modelStatus=null;root=column();root.setLayoutDirection(persian() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);root.setBackgroundColor(BG);root.setPadding(d(tvMode ? 36 : 16),d(tvMode ? 24 : 12),d(tvMode ? 36 : 16),d(tvMode ? 24 : 6));setContentView(root);
        LinearLayout top=new LinearLayout(this);top.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);top.setGravity(Gravity.CENTER_VERTICAL);
        if(!name.equals("library") && !name.equals("login") && !name.equals("guest") && !name.equals("update"))top.addView(button("Back", name.equals("film") ? this::backToCatalog : name.equals("series") ? this::showFilms : name.equals("settings") ? this::leaveSettings : name.equals("voices") ? (authenticated ? this::showProfile : this::showSettings) : name.equals("subscriptions") && authenticated ? this::showProfile : this::showLibrary));
        TextView heading=text(title,23,FG);heading.setTypeface(Typeface.DEFAULT_BOLD);heading.setGravity(Gravity.CENTER);
        top.addView(heading,new LinearLayout.LayoutParams(0,d(52),1));
        if (name.equals("library")) {
            Button settings = button(tvMode ? "Settings" : "", this::showSettings);
            settings.setContentDescription(tr("Settings"));
            Button profile = button(tvMode ? "Profile" : "", this::showProfile);
            profile.setContentDescription(tr("Profile"));
            icon(settings, android.R.drawable.ic_menu_preferences);
            icon(profile, android.R.drawable.ic_menu_myplaces);
            if (tvMode) {
                settings.setId(tvSettingsFocusId);
                settings.setFocusableInTouchMode(true);
                settings.setNextFocusDownId(tvOpenFocusId);
            }
            top.addView(profile);
            top.addView(settings);
        }
        add(root,top);
    }
    private void icon(Button button, int resource) {
        android.graphics.drawable.Drawable drawable = getDrawable(resource);
        if (drawable == null) return;
        drawable = drawable.mutate();
        drawable.setTint(FG);
        drawable.setBounds(0, 0, d(22), d(22));
        if (tvMode) {
            button.setCompoundDrawablesRelative(drawable, null, null, null);
            button.setCompoundDrawablePadding(d(6));
        } else {
            button.setCompoundDrawables(null, drawable, null, null);
            button.setGravity(Gravity.CENTER);
            button.setPadding(d(9), d(12), d(9), 0);
        }
    }
    private LinearLayout scroll(){ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout content=column();sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));return content;}
    private long watchingSince = -1;
    private final Runnable trialTick = this::updateTrial;
    private final Runnable subscriptionTick = this::refreshSubscriptionClock;
    private TextView subscriptionClock;
    private android.widget.ProgressBar subscriptionProgress;

    private boolean voiceAllowed(VoiceModel voice) {
        return (BuildConfig.FREE_TEST_VOICES && !voice.isFree() && prefs.getBoolean("testVoice:" + voice.sku, false)) || voice.isFree() || (authenticated && ownedVoices.contains(voice.sku)) || (previewEnabled() && prefs.getBoolean("previewVoice:" + voice.sku, false));
    }
    private boolean previewEnabled() { return BuildConfig.DEBUG && (!BuildConfig.CLOUD_LOGIN_REQUIRED || BuildConfig.TEST_CHECKOUT) && prefs.getBoolean("commercePreview", false); }
    private boolean trialEnabled() { return BuildConfig.CLOUD_LOGIN_REQUIRED || previewEnabled(); }
    private boolean accessActive(long now) { return (authenticated && SystemClock.elapsedRealtime() < cloudExpiryElapsed) || (previewEnabled() && prefs.getLong("previewExpiry", 0) > now); }
    private long quotaLeft(long now) {
        return PreviewAccess.remaining(prefs.getLong("previewWindow", -1) == PreviewAccess.window(now)
            ? prefs.getLong("previewUsed", 0) : 0);
    }
    private void accountWatchTime() {
        if (watchingSince < 0) return;
        long elapsed = SystemClock.elapsedRealtime() - watchingSince;
        watchingSince = -1;
        long now = System.currentTimeMillis();
        long used = PreviewAccess.QUOTA - quotaLeft(now);
        prefs.edit().putLong("previewWindow", PreviewAccess.window(now))
            .putLong("previewUsed", Math.min(PreviewAccess.QUOTA, used + elapsed)).apply();
    }
    private void updateTrial() {
        ui.removeCallbacks(trialTick);
        accountWatchTime();
        if (!trialEnabled() || !foreground || player == null || !player.isPlaying()) return;
        long now = System.currentTimeMillis();
        if (!accessActive(now) && quotaLeft(now) == 0) {
            showLibrary();
            offerSubscription();
            return;
        }
        if (!accessActive(now)) watchingSince = SystemClock.elapsedRealtime();
        ui.postDelayed(trialTick, 1000);
    }
    private void offerSubscription() {
        new AlertDialog.Builder(this).setMessage(tr("Free watch time is exhausted."))
            .setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("Subscriptions"), (dialog, which) -> showSubscriptions()).show();
    }
    private void refreshSubscriptionClock() {
        ui.removeCallbacks(subscriptionTick);
        if (!foreground || !screen.equals("subscriptions") || subscriptionClock == null) return;
        long now = System.currentTimeMillis();
        long left = Math.max(0, prefs.getLong("previewExpiry", 0) - now);
        long seconds = (left + 999) / 1000;
        String count = formatDuration(seconds);
        long elapsed = left == 0 ? 0 : Math.max(0, now - prefs.getLong("previewStart", now));
        if (subscriptionProgress != null) subscriptionProgress.setProgress(left == 0 ? 0
            : (int) (1000.0 * elapsed / (elapsed + (double) left)));
        subscriptionClock.setText(left > 0 ? tr("Preview subscription active") + "\n" + tr("Time remaining") + ": " + count
            + "\n" + tr("Time elapsed") + ": " + formatDuration(elapsed / 1000)
            : tr("No preview subscription") + " · " + tr("Free viewing left") + ": " + (quotaLeft(now) / 1000) + " s");
        ui.postDelayed(subscriptionTick, 1000);
    }

    private static String formatDuration(long seconds) {
        return String.format(Locale.ROOT, "%dd %02d:%02d:%02d", seconds / 86400,
            seconds / 3600 % 24, seconds / 60 % 60, seconds % 60);
    }

    private boolean versionBlocked;
    private boolean versionChecked;
    private void checkCloudVersion(Intent intent) {
        releasePlayer();
        startScreen("update", "Vidubl");
        add(root, text("Checking for updates…", 18, FG));
        int stamp = generation;
        files.execute(() -> {
            try {
                org.json.JSONObject policy = CloudSignIn.api("/api/update", null, null);
                int minimum = policy.getInt("min_build");
                String label = policy.getString("label");
                ui.post(() -> {
                    if (destroyed || generation != stamp) return;
                    versionChecked = true;
                    versionBlocked = minimum > 0 && (policy.optBoolean("exact") ? minimum != BuildConfig.VERSION_CODE : minimum > BuildConfig.VERSION_CODE);
                    if (versionBlocked) {
                        startScreen("update", "Vidubl");
                        add(root, text(tr("Update required") + ": " + label, 18, FG));
                        add(root, button("Retry", () -> checkCloudVersion(intent)));
                    } else if (authenticated) showLibrary();
                    else startAuthentication(intent);
                });
            } catch (Exception e) {
                ui.post(() -> {
                    if (destroyed || generation != stamp) return;
                    startScreen("update", "Vidubl");
                    add(root, text("Connect to the internet and try again.", 18, FG));
                    add(root, button("Retry", () -> checkCloudVersion(intent)));
                });
            }
        });
    }

    private void cloudError(Exception e) {
        if (e instanceof CloudSignIn.ApiError) {
            int status = ((CloudSignIn.ApiError)e).status;
            if (status == 426) { checkCloudVersion(getIntent()); return; }
            if (status == 401) { signOutCloud(); return; }
            if (status == 400 || status == 404) { error("Invalid or expired code."); return; }
        }
        error("Online service unavailable. Check your internet connection and try again.");
    }

    private void checkCoupon() {
        android.widget.EditText field = new android.widget.EditText(this);
        field.setSingleLine(true);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        new AlertDialog.Builder(this).setTitle(tr("Discount code")).setView(field)
            .setNegativeButton(tr("Cancel"), null).setPositiveButton(tr("Check"), (dialog, which) -> {
                String code = field.getText().toString().trim();
                String session = prefs.getString("cloudSession", null);
                int stamp = generation;
                files.execute(() -> {
                    try {
                        org.json.JSONObject offer = CloudSignIn.api("/api/coupons/redeem", session, "code=" + Uri.encode(code));
                        long deadline = accountDeadline(offer);
                        String details = offer.getString("sku") + " · " + formatDuration(Math.max(0, offer.getLong("expires") - offer.getLong("server_time")));
                        ui.post(() -> {
                            if (!destroyed && authenticated && java.util.Objects.equals(session, prefs.getString("cloudSession", null))) cloudExpiryElapsed = deadline;
                            if (!destroyed && generation == stamp) {
                                showProfile();
                                new AlertDialog.Builder(this).setTitle(details)
                                    .setMessage(tr("Gift subscription activated.")).setPositiveButton("OK", null).show();
                            }
                        });
                    } catch (Exception e) { ui.post(() -> { if (!destroyed && generation == stamp) cloudError(e); }); }
                });
            }).show();
    }

    private final java.util.ArrayList<org.json.JSONObject> catalog = new java.util.ArrayList<>();
    private final java.util.ArrayList<String> catalogTitles = new java.util.ArrayList<>();
    private android.widget.ArrayAdapter<String> filmRows;
    private android.widget.ArrayAdapter<String> genreRows;
    private Button filmMore;
    private int catalogRequest;
    private long filmCursor;
    private String filmSearch = "", filmGenre = "";
    private org.json.JSONObject currentSeries;

    private void backToCatalog() {
        if (currentSeries == null) showFilms(); else showSeries(currentSeries);
    }

    private android.widget.ImageView poster(org.json.JSONObject item, int height) {
        android.widget.ImageView image = new android.widget.ImageView(this);
        image.setLayoutParams(new LinearLayout.LayoutParams(-1,d(height)));
        image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        CatalogPosters.load(image,item.optString("cover"));
        return image;
    }

    private android.widget.ListView catalogList() {
        android.widget.ListView list = new android.widget.ListView(this);
        filmRows = new android.widget.ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, catalogTitles) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                LinearLayout row;
                if (recycled instanceof LinearLayout) row = (LinearLayout)recycled;
                else {
                    row = new LinearLayout(MainActivity.this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    android.widget.ImageView image = new android.widget.ImageView(MainActivity.this);
                    image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                    row.addView(image,new LinearLayout.LayoutParams(d(54),d(76)));
                    TextView label = text("",17,FG);
                    label.setPadding(d(12),0,d(12),0);
                    row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
                }
                ((TextView)row.getChildAt(1)).setText(getItem(position));
                CatalogPosters.load((android.widget.ImageView)row.getChildAt(0),catalog.get(position).optString("cover"));
                return row;
            }
        };
        list.setAdapter(filmRows);
        list.setRecyclerListener(row -> CatalogPosters.clear((android.widget.ImageView)((LinearLayout)row).getChildAt(0)));
        list.setOnItemClickListener((parent,row,index,id)-> {
            org.json.JSONObject item=catalog.get(index);
            if ("series".equals(item.optString("kind"))) showSeries(item); else showFilm(item);
        });
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        return list;
    }

    private void showSeries(org.json.JSONObject series) {
        currentSeries=series;
        startScreen("series",series.optString("title"));
        root.addView(poster(series, tvMode ? 120 : 100));
        TextView summary=text(series.optString("summary"),15,MUTED);
        summary.setMaxLines(2);
        add(root,summary);
        add(root,text("Episodes",18,FG));
        catalog.clear(); catalogTitles.clear();
        catalogList();
        filmMore=button("Load more",()->loadFilms(false));
        add(root,filmMore);
        loadFilms(true);
    }


    private void showFilms() {
        if (!authenticated) { loginScreen("Sign in to use Vidubl."); return; }
        releasePlayer();
        currentSeries = null;
        startScreen("films", "Films");
        android.widget.EditText query = new android.widget.EditText(this);
        query.setHint(tr("Search films")); query.setSingleLine(true);
        query.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
        add(root, query);
        android.widget.Spinner genres = new android.widget.Spinner(this);
        genreRows = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item);
        genreRows.add(tr("All genres")); genres.setAdapter(genreRows); add(root, genres);
        add(root, button("Search films", () -> {
            filmSearch = query.getText().toString().trim();
            filmGenre = genres.getSelectedItemPosition() > 0 ? String.valueOf(genres.getSelectedItem()) : "";
            loadFilms(true);
        }));
        catalog.clear(); catalogTitles.clear(); filmSearch = ""; filmGenre = "";
        catalogList();
        filmMore = button("Load more", () -> loadFilms(false));
        add(root, filmMore);
        add(root, button("Home", this::showLibrary));
        loadFilms(true);
    }

    private void loadFilms(boolean reset) {
        if (reset) { catalog.clear(); catalogTitles.clear(); filmRows.notifyDataSetChanged(); filmCursor = 0; }
        filmMore.setEnabled(false);
        int stamp = generation, sequence = ++catalogRequest;
        String path = "/api/films?after=" + filmCursor + (currentSeries != null ? "&series=" + currentSeries.optLong("series_id")
            : "&grouped=1&genre=" + Uri.encode(filmGenre) + "&q=" + Uri.encode(filmSearch));
        String session = prefs.getString("cloudSession", null);
        files.execute(() -> {
            try {
                org.json.JSONObject page = CloudSignIn.api(path, session, null);
                org.json.JSONArray titles = page.getJSONArray("films"), genres = page.getJSONArray("genres");
                ui.post(() -> {
                    if (destroyed || generation != stamp || sequence != catalogRequest) return;
                    if (genreRows.getCount() == 1) for (int n = 0; n < genres.length(); n++) genreRows.add(genres.optString(n));
                    for (int n = 0; n < titles.length(); n++) {
                        org.json.JSONObject film = titles.optJSONObject(n);
                        if (film != null) { catalog.add(film); catalogTitles.add(film.optString("title") + " · " + film.optString("genre") + ("episode".equals(film.optString("kind")) ? " · " + film.optString("series") + " #" + film.optInt("episode") : "")); }
                    }
                    filmRows.notifyDataSetChanged();
                    filmCursor = page.optLong("next", 0);
                    filmMore.setEnabled(filmCursor > 0);
                });
            } catch (Exception e) { ui.post(() -> {
                if (!destroyed && generation == stamp && sequence == catalogRequest) { filmMore.setEnabled(true); cloudError(e); }
            }); }
        });
    }

    private void showFilm(org.json.JSONObject film) {
        startScreen("film", film.optString("title"));
        LinearLayout content = scroll();
        content.addView(poster(film, tvMode ? 180 : 230));
        add(content, text(film.optString("genre"), 16, MUTED));
        if ("episode".equals(film.optString("kind"))) add(content, text(film.optString("series") + " #" + film.optInt("episode"), 18, FG));
        add(content, text(film.optString("summary"), 18, FG));
        add(content, button("Play", () -> {
            Uri media = Uri.parse(film.optString("media"));
            if (!"https".equals(media.getScheme())) { error("Invalid film link."); return; }
            long now = System.currentTimeMillis();
            if (trialEnabled() && !accessActive(now) && quotaLeft(now) == 0) { offerSubscription(); return; }
            new AlertDialog.Builder(this).setTitle(film.optString("title"))
                .setItems(new String[]{tr("Watch online"), tr("Download film")}, (dialog, choice) -> {
                    if (choice == 0) open(media, film.optString("title"), 0);
                    else {
                        try {
                            android.app.DownloadManager manager = getSystemService(android.app.DownloadManager.class);
                            if (manager == null) throw new IllegalStateException();
                            android.app.DownloadManager.Request download = new android.app.DownloadManager.Request(media)
                                .setTitle(film.optString("title"))
                                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                            manager.enqueue(download);
                        } catch (RuntimeException e) { error("Download unavailable."); }
                    }
                }).show();
        }));
    }

    private void showProfile() {
        if (!authenticated) { loginScreen("Sign in to use Vidubl."); return; }
        releasePlayer();
        startScreen("profile", "Profile");
        LinearLayout content = scroll();
        TextView avatar = text("✓", 32, FG);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(panel(0xff25292e, 16));
        avatar.setHeight(d(72));
        add(content, avatar);
        add(content, text("Signed in with Google", 18, FG));
        TextView giftStatus = text("Checking subscription…", 16, MUTED);
        add(content, giftStatus);
        refreshAccount(giftStatus);
        add(content, button("Voice models", this::showVoices));
        add(content, button("Subscriptions", this::showSubscriptions));
        add(content, button("Discount code", this::checkCoupon));
        add(content, button("Sign out", this::signOutCloud));
    }

    private static long accountDeadline(org.json.JSONObject account) throws org.json.JSONException {
        return AccountAccess.deadline(SystemClock.elapsedRealtime(), account.getLong("server_time"), account.getLong("expires"));
    }

    private void refreshAccount(TextView status) {
        String session = prefs.getString("cloudSession", null);
        if (!CloudSignIn.token(session)) return;
        int stamp = generation;
        files.execute(() -> {
            try {
                org.json.JSONObject account = CloudSignIn.api("/api/profile", session, null);
                long deadline = accountDeadline(account);
                org.json.JSONArray items = account.getJSONArray("voices");
                ui.post(() -> {
                    if (destroyed || !authenticated || !session.equals(prefs.getString("cloudSession", null))) return;
                    java.util.Set<String> before = new java.util.HashSet<>(ownedVoices);
                    applyAccount(deadline, items);
                    if (screen.equals("voices") && !before.equals(ownedVoices) && !voiceBusy) showVoices();
                    if (status != null && generation == stamp) {
                        long left = Math.max(0, deadline - SystemClock.elapsedRealtime()) / 1000;
                        status.setText(left > 0 ? tr("Time remaining") + ": " + formatDuration(left) : tr("No active gift subscription"));
                    }
                });
            } catch (Exception e) { ui.post(() -> {
                if (destroyed || !authenticated || !session.equals(prefs.getString("cloudSession", null))) return;
                if (e instanceof CloudSignIn.ApiError) {
                    int code = ((CloudSignIn.ApiError)e).status;
                    if (code == 401 || code == 426) { cloudError(e); return; }
                }
                if (status != null && generation == stamp) status.setText(tr("Subscription status unavailable"));
            }); }
        });
    }

    private void applyAccount(long deadline, org.json.JSONArray items) {
        cloudExpiryElapsed = deadline;
        ownedVoices.clear();
        for (int i = 0; i < items.length(); i++) ownedVoices.add(items.optString(i));
    }

    private void showTestPurchaseComplete() {
        new AlertDialog.Builder(this).setTitle(tr("Thank you for your test purchase"))
            .setMessage(tr("Preview only: no payment is collected."))
            .setPositiveButton(android.R.string.ok, null).show();
    }

    private void showSubscriptions() {
        releasePlayer();
        startScreen("subscriptions", "Subscriptions");
        LinearLayout list = scroll();
        String installer = null;
        try {
            installer = Build.VERSION.SDK_INT >= 30
                ? getPackageManager().getInstallSourceInfo(getPackageName()).getInstallingPackageName()
                : getPackageManager().getInstallerPackageName(getPackageName());
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) { }
        BillingCatalog.Store store = BillingCatalog.storeForInstaller(installer, tvMode);
        if (store == BillingCatalog.Store.PHONE_ONLY) {
            add(list, text("Buy on your Android phone, then use the same Google account on this TV.", 18, FG));
            if (authenticated) {
                TextView status = text("Checking subscription…", 16, FG);
                add(list, status);
                refreshAccount(status);
                add(list, button("Refresh account", () -> {
                    status.setText(tr("Checking subscription…"));
                    refreshAccount(status);
                }));
                add(list, button("Discount code", this::checkCoupon));
            }
            return;
        }
        add(list, text(store == BillingCatalog.Store.UNSUPPORTED ? "Install from Myket to purchase." :
            (store == BillingCatalog.Store.MYKET ? "Myket" : "Cafe Bazaar"), 18, FG));
        add(list, text("Purchases are not enabled yet.", 15, MUTED));
        if (authenticated) add(list, button("Discount code", this::checkCoupon));
        if (!BuildConfig.DEBUG || (BuildConfig.CLOUD_LOGIN_REQUIRED && !BuildConfig.TEST_CHECKOUT)) {
            add(list, button("Buy subscription", () -> error("In-app purchases are being prepared.")));
            return;
        }
        toggle(list, "Enable local commerce preview", "commercePreview", false);
        add(list, text("Preview only: no payment is collected.", 15, MUTED));
        subscriptionClock = text("No preview subscription", 18, FG);
        add(list, subscriptionClock);
        subscriptionProgress = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        subscriptionProgress.setMax(1000);
        add(list, subscriptionProgress);
        refreshSubscriptionClock();
        for (BillingCatalog.Pass pass : BillingCatalog.Pass.values()) {
            String summary = persian()
                ? String.format(new Locale("fa"), "%d ماه · %,d تومان", pass.months, pass.toman)
                : String.format(Locale.ENGLISH, "%d %s · %,d toman", pass.months, pass.months == 1 ? "month" : "months", pass.toman);
            add(list, text(summary, 18, FG));
            add(list, button("Preview purchase or renewal", () -> {
                if (!previewEnabled()) { error("Enable local commerce preview"); return; }
                new AlertDialog.Builder(this).setMessage(tr("Preview only: no payment is collected."))
                    .setNegativeButton(tr("Cancel"), null).setPositiveButton(tr("Simulate"), (dialog, which) -> {
                        long now = System.currentTimeMillis();
                        long expiry = prefs.getLong("previewExpiry", 0);
                        long start = expiry > now ? prefs.getLong("previewStart", now) : now;
                        prefs.edit().putLong("previewStart", start)
                            .putLong("previewExpiry", PreviewAccess.extend(now, expiry, pass.months)).apply();
                        refreshSubscriptionClock();
                        showTestPurchaseComplete();
                    }).show();
            }));
        }
    }

    private void showLibrary() {
        releasePlayer();
        startScreen("library", "Vidubl");
        add(root, text("Local videos · Persian subtitles · Offline narration", 14, MUTED));
        Button open = button("Open video file", () -> {
            long now = System.currentTimeMillis();
            if (trialEnabled() && !accessActive(now) && quotaLeft(now) == 0) offerSubscription();
            else pick(VIDEO, "video/*");
        });
        add(root, open);
        if (authenticated) {
            LinearLayout nav = new LinearLayout(this);
            nav.addView(button("Home", this::showLibrary), new LinearLayout.LayoutParams(0, -2, 1));
            nav.addView(button("Films", this::showFilms), new LinearLayout.LayoutParams(0, -2, 1));
            View spacer = new View(this);
            root.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1));
            add(root, nav);
        }
        if (tvMode) {
            add(root, button("Browse TV videos", this::browseTvVideos));
            add(root, text("Use the remote arrows and OK to select. Press Back to return.", 16, MUTED));
            open.setId(tvOpenFocusId);
            open.setFocusableInTouchMode(true);
            open.setNextFocusUpId(tvSettingsFocusId);
            open.requestFocus();
        }
    }

    private void pick(int request,String mime){
        Intent it=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE);
        it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(it, request); }
        catch (ActivityNotFoundException unavailable) {
            Intent fallback = new Intent(Intent.ACTION_GET_CONTENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(fallback, request); }
            catch (ActivityNotFoundException e) {
                if (tvMode && request == VIDEO) browseTvVideos();
                else error("The system file picker is unavailable.");
            }
        }
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (BuildConfig.CLOUD_LOGIN_REQUIRED && (versionBlocked || "update".equals(screen))) checkCloudVersion(intent);
        else if (BuildConfig.CLOUD_LOGIN_REQUIRED && (isAuthReturn(intent) || !authenticated)) startAuthentication(intent);
        else if (!openIntentVideo(intent)) showLibrary();
    }

    private void signOutCloud() {
        String session = prefs.getString("cloudSession", null);
        prefs.edit().remove("cloudSession").remove("oauthVerifier").apply();
        authenticated = false;
        cloudExpiryElapsed = 0;
        ownedVoices.clear();
        speech.select(VoiceModel.GANJI);
        pendingVideoIntent = null;
        setIntent(new Intent(Intent.ACTION_MAIN));
        releasePlayer();
        loginScreen("Sign in to use Vidubl.");
        if (CloudSignIn.token(session)) files.execute(() -> {
            try { CloudSignIn.revoke(session); }
            catch (IOException ignored) { /* Local sign-out still takes effect. */ }
        });
    }

    private boolean isAuthReturn(Intent value) {
        Uri uri = value == null ? null : value.getData();
        return uri != null && "vodub-auth".equals(uri.getScheme()) && "login".equals(uri.getHost()) && "/return".equals(uri.getPath());
    }

    private AlertDialog loginDialog;

    private void loginScreen(String message) {
        if (loginDialog != null) { loginDialog.dismiss(); loginDialog = null; }
        if (authBusy) {
            startScreen("login", "Vidubl");
            add(root, text(message, 16, FG));
            return;
        }
        showGuestHome();
        loginDialog = new AlertDialog.Builder(this)
            .setTitle(tr("Profile"))
            .setMessage(tr(message))
            .setPositiveButton(tr("Sign in with Google"), (dialog, which) -> beginGoogleSignIn())
            .setNegativeButton(tr("Close"), null)
            .create();
        loginDialog.show();
    }

    private void showGuestHome() {
        startScreen("guest", "Vidubl");
        add(root, button("Profile", this::showProfile));
        add(root, button("Open video file", () -> loginScreen("Sign in to use Vidubl.")));
    }

    private void beginGoogleSignIn() {
        String verifier = CloudSignIn.verifier();
        prefs.edit().putString("oauthVerifier", verifier).apply();
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(CloudSignIn.ORIGIN + "/auth/google?android_challenge=" + CloudSignIn.challenge(verifier))));
        } catch (ActivityNotFoundException e) { error("No browser is available for Google sign-in."); }
    }

    private void startAuthentication(Intent intent) {
        Uri data = intent == null ? null : intent.getData();
        if (data != null && Intent.ACTION_VIEW.equals(intent.getAction())
                && ("content".equals(data.getScheme()) || "file".equals(data.getScheme()))) {
            pendingVideoIntent = intent;
        }
        if (authBusy || versionBlocked || "update".equals(screen) && !versionChecked) return;
        if (authenticated && isAuthReturn(intent)) return;
        boolean returning = isAuthReturn(intent);
        String code = returning ? intent.getData().getQueryParameter("code") : null;
        String verifier = prefs.getString("oauthVerifier", null);
        String saved = prefs.getString("cloudSession", null);
        boolean exchange = CloudSignIn.token(verifier) && (returning ? CloudSignIn.token(code) : !CloudSignIn.token(saved));
        if (returning && !exchange) { loginScreen("Sign-in expired. Start again."); return; }
        if (!exchange && !CloudSignIn.token(saved)) { loginScreen("Sign in to use Vidubl."); return; }
        authBusy = true;
        loginScreen("Checking sign-in…");
        files.execute(() -> {
            String result = null;
            boolean unavailable = false;
            try {
                if (exchange) result = CloudSignIn.exchange(code, verifier);
                else if (CloudSignIn.active(saved)) result = saved;
            } catch (Exception e) { unavailable = true; }
            String session = result;
            boolean failed = unavailable;
            ui.post(() -> {
                authBusy = false;
                if (destroyed) return;
                if (session != null) {
                    prefs.edit().putString("cloudSession", session).remove("oauthVerifier").apply();
                    authenticated = true;
                    refreshAccount(null);
                    Intent video = pendingVideoIntent;
                    pendingVideoIntent = null;
                    setIntent(new Intent(Intent.ACTION_MAIN));
                    if (!openIntentVideo(video)) showLibrary();
                } else {
                    if (!failed) prefs.edit().remove("cloudSession").apply();
                    loginScreen(exchange ? "Sign-in expired or failed. Start again." : failed ? "Sign-in could not be checked. Connect to the internet and try again." : "Sign in to use Vidubl.");
                    if (failed && !exchange) add(root, button("Retry sign-in check", () -> startAuthentication(intent)));
                }
            });
        });
    }

    private boolean openIntentVideo(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return false;
        Uri uri = intent.getData();
        if (uri == null || !("content".equals(uri.getScheme()) || "file".equals(uri.getScheme()))) return false;
        open(uri, name(uri), 0);
        return true;
    }

    private void browseTvVideos() {
        if (!tvMode) return;
        String permission = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_VIDEO : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{permission}, TV_MEDIA);
            return;
        }
        startScreen("tv-videos", "TV videos");
        LinearLayout list = scroll();
        add(list, text("Loading videos…", 16, MUTED));
        final int ticket = generation;
        files.execute(() -> {
            ArrayList<Uri> entries = new ArrayList<>();
            ArrayList<String> titles = new ArrayList<>();
            Uri base = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            try (Cursor cursor = getContentResolver().query(base, new String[]{"_id", OpenableColumns.DISPLAY_NAME}, null, null, "date_added DESC")) {
                if (cursor != null) while (entries.size() < 500 && cursor.moveToNext()) {
                    entries.add(ContentUris.withAppendedId(base, cursor.getLong(0)));
                    titles.add(cursor.getString(1));
                }
            } catch (RuntimeException e) { android.util.Log.w("Vidubl", "TV media query failed", e); }
            ui.post(() -> {
                if (destroyed || generation != ticket) return;
                list.removeAllViews();
                if (entries.isEmpty()) add(list, text("No indexed videos found. Try opening the file from a TV file manager.", 16, MUTED));
                for (int i = 0; i < entries.size(); i++) {
                    Uri video = entries.get(i);
                    String title = titles.get(i) == null ? tr("Video") : titles.get(i);
                    Button entry = button(title, () -> open(video, title, 0));
                    add(list, entry);
                    if (i == 0) entry.requestFocus();
                }
            });
        });
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != TV_MEDIA || !tvMode) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) browseTvVideos();
        else error("TV video access was not granted. You can still open a file from a TV file manager.");
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==EXPORT){
            byte[] bytes=exportData;exportData=null;
            if(bytes!=null&&result==RESULT_OK&&data!=null&&data.getData()!=null){
                Uri output=data.getData();files.execute(()->{
                    try(OutputStream out=getContentResolver().openOutputStream(output,"w")){
                        if(out==null)throw new IOException("Cannot open output");out.write(bytes);ui.post(()->error("Subtitle saved."));
                    }catch(IOException|RuntimeException e){ui.post(()->error("Could not save the subtitle."));}
                });
            }
            return;
        }
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(request==VIDEO){open(uri,name(uri),0);return;}
        if(request!=SUBTITLE||pendingMovie==null||!pendingMovie.equals(movie)||player==null)return;
        Uri target=pendingMovie;String title=pendingTitle;long position=player.getCurrentPosition();int ticket=generation;
        status.setText(tr("Checking subtitle file…"));
        files.execute(()->{
            File dir=new File(getFilesDir(),"subtitles"), tmp=null;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                SubtitleFiles.Document doc=SubtitleFiles.read(in);dir.mkdirs();tmp=File.createTempFile("import-",".tmp",dir);
                try(FileOutputStream out=new FileOutputStream(tmp)){out.write(doc.data);}
                File destination=new File(dir,key(target));if(!tmp.renameTo(destination))throw new IOException("Cannot save subtitle");
                prefs.edit().putString("mime:"+key(target),doc.type).apply();
                ui.post(()->{if(!destroyed&&ticket==generation)open(target,title,position);});
            }catch(IOException|RuntimeException e){ui.post(()->{if(!destroyed&&ticket==generation)status.setText(tr("Could not open subtitles. Choose a text SRT, ASS/SSA, or WebVTT file."));});}
            finally{if(tmp!=null)tmp.delete();}
        });
    }
    private String name(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)return c.getString(0);}catch(RuntimeException ignored){}return tr("Video");}
    private static String key(Uri uri){return UUID.nameUUIDFromBytes(uri.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
    private boolean showSubs(){return prefs.getBoolean("display",true);}
    private boolean readSubs(){return prefs.getBoolean("speech",true);}
    private void pickPlaybackVoice() {
        List<VoiceModel> ready = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (VoiceModel voice : VoiceModel.values()) {
            if (Models.ready(this, voice)) {
                ready.add(voice);
                names.add(voice.title + (voiceAllowed(voice) ? "" : " · " + tr("Sample only")));
            }
        }
        if (ready.isEmpty()) { error("Download a voice from your profile first."); return; }
        new AlertDialog.Builder(this).setTitle(tr("Voices"))
            .setSingleChoiceItems(names.toArray(new String[0]), ready.indexOf(playbackVoice), (dialog, which) -> {
                VoiceModel voice = ready.get(which);
                dialog.dismiss();
                if (voiceAllowed(voice)) selectDownloadedVoice(voice);
                else if (BuildConfig.FREE_TEST_VOICES) new AlertDialog.Builder(this).setTitle(voice.title)
                    .setMessage(tr("Unlock this downloaded voice for narration at no charge?"))
                    .setNegativeButton(tr("Cancel"), null)
                    .setPositiveButton(tr("Free test purchase"), (confirmation, action) -> {
                        prefs.edit().putBoolean("testVoice:" + voice.sku, true).apply();
                        selectDownloadedVoice(voice);
                    }).show();
                else error("This downloaded voice is available for samples only.");
            }).setNegativeButton(tr("Close"), null).show();
    }

    private void selectDownloadedVoice(VoiceModel voice) {
        playbackVoice = voice;
        prefs.edit().putString("playbackVoice", voice.name()).apply();
        speech.select(voice);
        lastCueTime = Long.MIN_VALUE;
        lastCue = "";
        if (player != null && player.isPlaying()) syncSpeech();
        else if (screen.equals("voices")) showVoices();
    }

    private void applySubs(){if(playerView!=null&&playerView.getSubtitleView()!=null)playerView.getSubtitleView().setVisibility(showSubs()?View.VISIBLE:View.INVISIBLE);if(subtitleButton!=null)subtitleButton.setText(tr(showSubs()?"Hide subs":"Show subs"));}
    private void open(Uri uri,String title,long position){
        open(uri, title, position, 0, true);
    }

    private void open(Uri uri, String title, long position, int attempt, boolean autoplay) {
        releasePlayer();
        if (versionBlocked) { checkCloudVersion(getIntent()); return; }
        if (BuildConfig.CLOUD_LOGIN_REQUIRED && !authenticated) {
            startAuthentication(getIntent());
            return;
        }
        long now = System.currentTimeMillis();
        if (trialEnabled() && !accessActive(now) && quotaLeft(now) == 0) {
            showLibrary();
            offerSubscription();
            return;
        }
        speech.select(voiceAllowed(playbackVoice) ? playbackVoice : VoiceModel.GANJI);
        recoveryCount = attempt;
        lastFailureReported = false;
        recoveryPosition = position;
        resetHealthClock(position);
        movie = uri;
        movieTitle = title;
        screen = "player";
        generation++;
        modelStatus = null;
        FrameLayout theater = new FrameLayout(this);
        theater.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        theater.setBackgroundColor(Color.BLACK);
        setContentView(theater);
        setTheaterSystemBars(true);

        playerView = new PlayerView(localizedContext());
        playerView.setShowSubtitleButton(false);
        if (tvMode) playerView.setFocusable(true);
        playerView.setControllerHideOnTouch(true);
        playerView.setControllerShowTimeoutMs(0);
        theater.addView(playerView, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout overlay = column();
        overlay.setBackgroundColor(0xc0101114);
        overlay.setPadding(d(tvMode ? 32 : 8), d(tvMode ? 18 : 4), d(tvMode ? 32 : 8), d(4));
        theater.addView(overlay, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        LinearLayout tools = new LinearLayout(this);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        Button more = button("⋮", () -> {});
        more.setContentDescription(tr("Video options"));
        more.setOnClickListener(v -> movieMenu(more));
        tools.addView(more);
        TextView heading = text(title, 14, FG);
        heading.setSingleLine();
        heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.setPadding(d(8), 0, d(8), 0);
        tools.addView(heading, new LinearLayout.LayoutParams(0, d(46), 1));
        subtitleButton = button("", () -> {
            prefs.edit().putBoolean("display", !showSubs()).apply();
            applySubs();
        });
        tools.addView(subtitleButton);
        tools.addView(button("Settings", this::showSettings));
        overlay.addView(tools);
        if (tvMode) {
            LinearLayout transport = new LinearLayout(this);
            Button back = button("Back", this::showLibrary);
            Button rewind = button("−10 s", () -> seekRelative(-10_000));
            rewind.setContentDescription(tr("Seek back 10 seconds"));
            playerPlayButton = button("Pause", this::toggleMovie);
            Button forward = button("+10 s", () -> seekRelative(10_000));
            forward.setContentDescription(tr("Seek forward 10 seconds"));
            for (Button control : new Button[] {back, rewind, playerPlayButton, forward}) {
                control.setSingleLine(true);
                transport.addView(control, new LinearLayout.LayoutParams(0, -2, 1));
            }
            overlay.addView(transport);
        }
        status = text("Preparing video and subtitles…", 12, MUTED);
        status.setMaxLines(2);
        overlay.addView(status);
        playerView.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener) overlay::setVisibility);
        overlay.setVisibility(View.GONE);
        DefaultRenderersFactory renderers = new DefaultRenderersFactory(this).setEnableDecoderFallback(true);
        if (attempt > 0) {
            renderers.setMediaCodecSelector((mime, secure, tunneling) -> {
                List<androidx.media3.exoplayer.mediacodec.MediaCodecInfo> available = new ArrayList<>(
                    MediaCodecSelector.DEFAULT.getDecoderInfos(mime, secure, tunneling));
                if (mime != null && mime.startsWith("video/")) {
                    available.sort(Comparator.comparing(info -> !info.softwareOnly));
                }
                return available;
            });
        }
        player = new ExoPlayer.Builder(this, renderers).build();
        player.setSeekParameters(SeekParameters.CLOSEST_SYNC);
        player.setVideoFrameMetadataListener((presentationTimeUs, releaseTimeNs, format, mediaFormat) ->
            lastVideoFrameAt = SystemClock.elapsedRealtime());
        final ExoPlayer current = player;
        playerView.setPlayer(new ForwardingPlayer(current) {
            @Override public void seekBack() { seekRelative(-current.getSeekBackIncrement()); }
            @Override public void seekForward() { seekRelative(current.getSeekForwardIncrement()); }
            @Override public void seekTo(long positionMs) { queueSeek(positionMs, false); }
            @Override public void seekTo(int mediaItemIndex, long positionMs) {
                if (mediaItemIndex == current.getCurrentMediaItemIndex()) queueSeek(positionMs, false);
            }
        });
        applySubs();
        player.setAudioAttributes(new androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
        player.setHandleAudioBecomingNoisy(true);
        File sub=new File(new File(getFilesDir(),"subtitles"),key(uri));String mime=prefs.getString("mime:"+key(uri),null);
        boolean imported=sub.isFile()&&mime!=null;
        MediaItem.Builder item=new MediaItem.Builder().setUri(uri);
        if(imported)item.setSubtitleConfigurations(Collections.singletonList(new MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(sub)).setMimeType(mime).setLanguage("fa").setLabel("Vidubl import").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()));
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredTextLanguages("fa","fas","per","pes","und").setSelectUndeterminedTextLanguage(true).build());
        player.addListener(new Player.Listener(){
            public void onCues(CueGroup group){cues=group;syncSpeech();}
            @Override public void onEvents(Player source, Player.Events events) {
                if (source != player || playerView == null) return;
                if (playerPlayButton != null) playerPlayButton.setText(tr(source.getPlayWhenReady() ? "Pause" : "Play"));
                int state = source.getPlaybackState();
                playerView.setKeepScreenOn(source.getPlayWhenReady()
                    && (state == Player.STATE_READY || state == Player.STATE_BUFFERING));
            }

            @Override public void onIsPlayingChanged(boolean playing) {
                if (current != player) return;
                ui.removeCallbacks(trialTick);
                accountWatchTime();
                if (playing) { syncSpeech(); ui.post(trialTick); }
            }
            @Override public void onPlayWhenReadyChanged(boolean playing, int reason) {
                if (!playing) { speech.stop(); lastCueTime=Long.MIN_VALUE; }
            }
            public void onPositionDiscontinuity(Player.PositionInfo old,Player.PositionInfo next,int reason){
                resetHealthClock(next.positionMs);
                speech.stop();lastCueTime=Long.MIN_VALUE;lastCue="";cues=CueGroup.EMPTY_TIME_ZERO;
            }
            public void onTracksChanged(Tracks tracks){
                if(player==null)return;Tracks.Group best=null;int index=-1,score=-1;
                for(Tracks.Group g:tracks.getGroups())if(g.getType()==C.TRACK_TYPE_TEXT)for(int i=0;i<g.length;i++)if(g.isTrackSupported(i)){
                    Format f=g.getTrackFormat(i);String lang=f.language==null?"":f.language.toLowerCase(Locale.ROOT);
                    int rank="Vidubl import".equals(f.label)?4:(lang.equals("fa")||lang.startsWith("fa-")||lang.equals("fas")||lang.equals("per")||lang.equals("pes"))?3:(lang.isEmpty()||lang.equals("und"))?2:1;
                    if(rank>score){best=g;index=i;score=rank;}
                }
                if(best==null){status.setText(tr("No supported subtitle track. Import one from the video menu."));return;}
                if(!best.isTrackSelected(index))player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setOverrideForType(new TrackSelectionOverride(best.getMediaTrackGroup(),index)).build());
                status.setText(tr(score==4 ? "Imported subtitles" : "Embedded subtitles"));
            }
            public void onPlayerError(PlaybackException e) {
                if (current != player) return;
                boolean decoderError = e.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
                    || e.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED;
                if (decoderError && recoveryCount == 0) ui.post(() -> {
                    if (current == player && foreground) recoverPlayback();
                });
                else reportPlaybackProblem();
            }
        });
        speech.warm();
        duck(false);
        player.setMediaItem(item.build(),position);
        player.prepare();
        player.setPlayWhenReady(autoplay);
        ui.removeCallbacks(healthTick);
        if (foreground) ui.postDelayed(healthTick, 2_000);
        playerView.hideController();
        if (tvMode) playerView.requestFocus();
    }

    private void toggleMovie() {
        if (player == null) return;
        if (player.getPlayWhenReady()) player.pause(); else player.play();
    }

    private void seekRelative(long offset) { queueSeek(offset, true); }

    private void queueSeek(long value, boolean relative) {
        if (player == null || !player.isCurrentMediaItemSeekable()) return;
        long duration = player.getDuration() == C.TIME_UNSET ? Long.MAX_VALUE : player.getDuration();
        if (relative) seeks.target(player.getCurrentPosition(), value, duration);
        else seeks.absolute(value, duration);
        ui.removeCallbacks(commitSeek);
        ui.postDelayed(commitSeek, 180);
    }

    private void applyQueuedSeek() {
        long target = seeks.consume();
        if (player == null || target < 0) return;
        recoveryPosition = target;
        resetHealthClock(target);
        player.seekTo(target);
    }

    private void resetHealthClock(long position) {
        lastPositionMs = position;
        lastProgressAt = SystemClock.elapsedRealtime();
        lastVideoFrameAt = lastProgressAt;
    }

    private void checkPlaybackHealth() {
        if (player == null || !foreground || lastFailureReported) return;
        long now = SystemClock.elapsedRealtime();
        long position = player.getCurrentPosition();
        if (seeks.queued() || !player.getPlayWhenReady() || player.getPlaybackSuppressionReason() != Player.PLAYBACK_SUPPRESSION_REASON_NONE
                || player.getPlaybackState() == Player.STATE_ENDED) {
            resetHealthClock(position);
        } else {
            if (position != lastPositionMs && player.isPlaying()) {
                lastPositionMs = position;
                recoveryPosition = position;
                lastProgressAt = now;
            }
            Format video = player.getVideoFormat();
            long duration = player.getDuration();
            boolean nearEnd = duration != C.TIME_UNSET && duration - position < 1_500;
            boolean frozenVideo = !nearEnd && player.isPlaying() && video != null && video.frameRate >= 1f
                && now - lastVideoFrameAt > 20_000;
            if (now - lastProgressAt > 16_000 || frozenVideo) {
                if (recoveryCount == 0) recoverPlayback();
                else reportPlaybackProblem();
                return;
            }
        }
        ui.postDelayed(healthTick, 2_000);
    }

    private void recoverPlayback() {
        if (player == null || movie == null || lastFailureReported) return;
        if (recoveryCount > 0) { reportPlaybackProblem(); return; }
        open(movie, movieTitle, recoveryPosition, recoveryCount + 1, true);
    }

    private void reportPlaybackProblem() {
        if (player == null || playerView == null) return;
        lastFailureReported = true;
        player.pause();
        speech.stop();
        playerView.showController();
        status.setText(tr("Playback stalled or could not decode. Use Retry playback in the video menu."));
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (tvMode && "library".equals(screen) && event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP) {
            View focused = getCurrentFocus();
            if ((focused == null || focused.getId() == tvOpenFocusId) && event.getAction() == KeyEvent.ACTION_DOWN) {
                View settings = findViewById(tvSettingsFocusId);
                if (settings != null && settings.requestFocus()) return true;
            }
        }
        if (player == null || playerView == null || !screen.equals("player")) return super.dispatchKeyEvent(event);
        int key = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        boolean visible = playerView.isControllerFullyVisible();
        if (key == KeyEvent.KEYCODE_SPACE || key == KeyEvent.KEYCODE_K || key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            if (down && event.getRepeatCount() == 0) toggleMovie();
            return true;
        }
        if (key == KeyEvent.KEYCODE_MEDIA_PLAY || key == KeyEvent.KEYCODE_MEDIA_PAUSE) {
            if (down) { if (key == KeyEvent.KEYCODE_MEDIA_PLAY) player.play(); else player.pause(); }
            return true;
        }
        if (key == KeyEvent.KEYCODE_MEDIA_REWIND || key == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
                || key == KeyEvent.KEYCODE_J || key == KeyEvent.KEYCODE_L) {
            if (down) seekRelative(key == KeyEvent.KEYCODE_MEDIA_REWIND || key == KeyEvent.KEYCODE_J ? -10_000 : 10_000);
            return true;
        }
        if (key == KeyEvent.KEYCODE_MENU || (down && !visible && isNavigationKey(key))) {
            if (down && event.getRepeatCount() == 0) {
                if (visible) { playerView.hideController(); playerView.requestFocus(); }
                else { playerView.showController(); if (playerPlayButton != null) playerPlayButton.requestFocus(); }
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private static boolean isNavigationKey(int key) {
        return key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_TAB
            || key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN
            || key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT;
    }
    private void movieMenu(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor);
        menu.getMenu().add(tr("Retry playback")).setOnMenuItemClickListener(i -> {
            if (player != null) open(movie, movieTitle, lastFailureReported ? recoveryPosition : player.getCurrentPosition(), 1, true);
            return true;
        });
        menu.getMenu().add(tr("Import subtitle file")).setOnMenuItemClickListener(i->{pendingMovie=movie;pendingTitle=movieTitle;pick(SUBTITLE,"*/*");return true;});
        if(prefs.contains("mime:"+key(movie)))menu.getMenu().add(tr("Use embedded subtitles")).setOnMenuItemClickListener(i->{prefs.edit().remove("mime:"+key(movie)).apply();new File(new File(getFilesDir(),"subtitles"),key(movie)).delete();open(movie,movieTitle,player.getCurrentPosition());return true;});
        menu.getMenu().add(tr("Export embedded subtitles as SRT")).setOnMenuItemClickListener(i->{exportSubtitle();return true;});
        menu.show();
    }
    private void exportSubtitle(){
        Uri uri=movie;String title=movieTitle;int ticket=generation;
        status.setText(tr("Extracting embedded subtitles…"));
        files.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                byte[] data=MkvSubtitles.extract(in);
                ui.post(()->{
                    if(destroyed||ticket!=generation)return;
                    status.setText(tr("Subtitles extracted. Choose where to save them."));exportData=data;
                    Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/x-subrip").putExtra(Intent.EXTRA_TITLE,title.replaceFirst("\\.[^.]+$","")+".srt");
                    try{startActivityForResult(save,EXPORT);}catch(ActivityNotFoundException e){exportData=null;error("The system file picker is unavailable.");}
                });
            }catch(IOException|RuntimeException e){ui.post(()->{if(!destroyed&&ticket==generation)status.setText(tr("No extractable text track was found in this MKV."));});}
        });
    }
    private void syncSpeech(){
        if(player==null||!player.isPlaying()||!readSubs())return;
        StringBuilder line=new StringBuilder();for(Cue cue:cues.cues)if(cue.text!=null){if(line.length()>0)line.append(' ');line.append(cue.text);}
        String words=SubtitleFiles.speech(line.toString());
        if (words.isEmpty()) {
            speech.clearPending();
            lastCueTime = Long.MIN_VALUE;
            lastCue = "";
            return;
        }
        if(cues.presentationTimeUs==lastCueTime&&words.equals(lastCue))return;
        lastCueTime=cues.presentationTimeUs;lastCue=words;
        speech.narrate(words, prefs.getFloat("speed", DEFAULT_NARRATION_SPEED), prefs.getFloat("narrationGainV2", DEFAULT_NARRATION_VOLUME));
    }
    @Override public void duck(boolean on) {
        if (player != null) player.setVolume((on ? prefs.getFloat("duck", DEFAULT_DUCK_VOLUME) : 1f) * prefs.getFloat("movieVolume", DEFAULT_MOVIE_VOLUME));
        if (on && modelStatus != null && screen.equals("voices")) modelStatus.setText(tr("Playing sample…"));
    }
    @Override public void sampleCompleted() {
        if (modelStatus != null && screen.equals("voices")) modelStatus.setText(tr("Sample playback completed."));
    }
    @Override public void error(String message){if(!destroyed){if(modelStatus!=null)modelStatus.setText(tr(message));Toast.makeText(this,tr(message),Toast.LENGTH_SHORT).show();}}
    private void releasePlayer(){
        accountWatchTime();
        ui.removeCallbacks(trialTick);
        ui.removeCallbacks(subscriptionTick);
        ui.removeCallbacks(healthTick);
        ui.removeCallbacks(commitSeek);
        seeks.consume();
        speech.stop();if(playerView!=null){playerView.setPlayer(null);playerView=null;}
        if(player!=null){ExoPlayer old=player;player=null;old.release();}
        cues=CueGroup.EMPTY_TIME_ZERO;lastCueTime=Long.MIN_VALUE;lastCue="";subtitleButton=null;playerPlayButton=null;
    }
    private void toggle(LinearLayout list,String title,String key,boolean def){Switch s=new Switch(this);s.setText(tr(title));s.setTextColor(FG);s.setChecked(prefs.getBoolean(key,def));s.setPadding(0,d(10),0,d(10));s.setOnCheckedChangeListener((b,v)->prefs.edit().putBoolean(key,v).apply());add(list,s);}
    private void slider(LinearLayout list, String title, String key, float min, float max, float defaultValue) {
        int minimum = Math.round(min * 100);
        int maximum = Math.round(max * 100);
        int saved = Math.round(prefs.getFloat(key, defaultValue) * 100);
        int current = Math.max(minimum, Math.min(maximum, saved));
        TextView label = text(tr(title) + "  " + current + "%", 15, FG);
        add(list, label);
        SeekBar bar = new SeekBar(this);
        bar.setMax(maximum - minimum);
        bar.setProgress(current - minimum);
        bar.setContentDescription(tr(title));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int percent = minimum + progress;
                label.setText(tr(title) + "  " + percent + "%");
                if (fromUser) prefs.edit().putFloat(key, percent / 100f).apply();
            }
        });
        add(list, bar);
    }

    private void showSettings() {
        if (player != null) {
            settingsMovie = movie;
            settingsMovieTitle = movieTitle;
            settingsMoviePosition = player.getCurrentPosition();
        }
        releasePlayer();
        startScreen("settings", "Settings");
        LinearLayout content = scroll();
        add(content, text("Language", 16, FG));
        LinearLayout languages = new LinearLayout(this);
        Button english = button("English", () -> setLanguage("en"));
        Button farsi = button("فارسی", () -> setLanguage("fa"));
        english.setEnabled(persian());
        farsi.setEnabled(!persian());
        languages.addView(english, new LinearLayout.LayoutParams(0, -2, 1));
        languages.addView(farsi, new LinearLayout.LayoutParams(0, -2, 1));
        add(content, languages);
        toggle(content, "Show subtitle text", "display", true);
        toggle(content, "Read Persian subtitles aloud", "speech", true);
        slider(content, "Narration speed", "speed", 0.65f, 1.5f, DEFAULT_NARRATION_SPEED);
        slider(content, "Narration volume", "narrationGainV2", 0, NarrationGain.MAX, DEFAULT_NARRATION_VOLUME);
        slider(content, "Movie volume", "movieVolume", 0, 1, DEFAULT_MOVIE_VOLUME);
        slider(content, "Movie volume during narration", "duck", 0, 1, DEFAULT_DUCK_VOLUME);
        add(content, button("Choose downloaded voice", this::pickPlaybackVoice));
        if (!BuildConfig.CLOUD_LOGIN_REQUIRED) add(content, button("Voice models", this::showVoices));
        View spacing = new View(this);
        content.addView(spacing, new LinearLayout.LayoutParams(-1, d(16), 1));
        TextView credit = text("Developer: Ramtin Ahmadi", 13, MUTED);
        credit.setTextDirection(View.TEXT_DIRECTION_LTR);
        credit.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        add(content, credit);
    }

    private void showVoices() {
        speech.stop();
        startScreen("voices", "Voice models");
        LinearLayout list = scroll();
        modelStatus = text(voiceBusy ? "Preparing voice…" : "Download a voice once to use it offline.", 14, MUTED);
        add(list, modelStatus);
        if (BuildConfig.FREE_TEST_VOICES) add(list, text("Voice test purchases are free. No payment is collected.", 15, FG));
        add(list, button("Choose downloaded voice", this::pickPlaybackVoice));
        for (VoiceModel voice : VoiceModel.values()) {
            add(list, text(voice.title + " · " + String.format(Locale.ROOT, "%.1f MB", voice.bytes / 1_000_000f), 18, FG));
            boolean installed = Models.ready(this, voice);
            if (voice.isCompactVariant()) add(list, text("Smaller edition of the same voice", 14, MUTED));
            if (!voiceAllowed(voice)) {
                if (!voiceBusy) {
                    add(list, button("Play voice sample", () -> requestVoiceSample(voice)));
                    if (installed) add(list, button("Remove sample download", () -> confirmVoiceRemoval(voice)));
                }
                if (BuildConfig.FREE_TEST_VOICES) {
                    if (!voiceBusy) add(list, button("Free test purchase", () -> {
                        prefs.edit().putBoolean("testVoice:" + voice.sku, true).apply();
                        showVoices();
                        showTestPurchaseComplete();
                    }));
                } else if (tvMode) add(list, text("Buy on your Android phone, then use the same Google account on this TV.", 14, MUTED));
                else add(list, button("Buy voice", () -> error("In-app purchases are being prepared.")));
                continue;
            }
            add(list, text(voice.isFree() ? (installed ? "Default voice · Installed" : "Default voice · Free")
                : (installed ? "Voice installed" : "Voice available to download"), 14, MUTED));
            if (voiceBusy) continue;
            if (installed) {
                if (playbackVoice == voice) add(list, text("Selected for narration", 14, FG));
                Button sample = button("Play voice sample", () -> requestVoiceSample(voice));
                add(list, sample);
                if (tvMode && voice.isFree()) {
                    sample.setFocusableInTouchMode(true);
                    sample.requestFocus();
                }
                add(list, button("Remove voice", () -> confirmVoiceRemoval(voice)));
            } else {
                Button download = button("Download voice", () -> changeVoice(voice, true));
                add(list, download);
                add(list, button("Play voice sample", () -> requestVoiceSample(voice)));
                if (tvMode && voice.isFree()) {
                    download.setFocusableInTouchMode(true);
                    download.requestFocus();
                }
            }
        }
    }

    private void requestVoiceSample(VoiceModel voice) {
        if (voiceBusy) return;
        if (Models.ready(this, voice)) { playFixedVoiceSample(voice); return; }
        new AlertDialog.Builder(this).setTitle(voice.title)
            .setMessage(tr("Download this model to hear a free sample. This does not unlock narration.")
                + "\n" + String.format(Locale.ROOT, "%.1f MB", voice.bytes / 1_000_000f))
            .setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("Download and play sample"), (dialog, which) -> changeVoice(voice, true, true)).show();
    }

    private void playFixedVoiceSample(VoiceModel voice) {
        if (!screen.equals("voices") || !Models.ready(this, voice)) return;
        modelStatus.setText(tr("Generating sample…"));
        speech.preview(voice, SubtitleFiles.speech("سلام! این یک نمونه از صدای گویندهٔ فارسی است."),
            prefs.getFloat("speed", DEFAULT_NARRATION_SPEED),
            Math.max(0.4f, prefs.getFloat("narrationGainV2", DEFAULT_NARRATION_VOLUME)));
    }

    private void confirmVoiceRemoval(VoiceModel voice) {
        new AlertDialog.Builder(this).setTitle(voice.title)
            .setMessage(tr("Remove this downloaded voice?"))
            .setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("Remove voice"), (dialog, which) -> changeVoice(voice, false)).show();
    }

    private void changeVoice(VoiceModel voice, boolean install) {
        changeVoice(voice, install, false);
    }

    private void changeVoice(VoiceModel voice, boolean install, boolean sampleOnly) {
        if (voiceBusy || (install && !sampleOnly && !voiceAllowed(voice))) return;
        voiceBusy = true;
        speech.unload();
        showVoices();
        Context app = getApplicationContext();
        boolean allowModelDownload = sampleOnly || voiceAllowed(voice);
        files.execute(() -> {
            boolean success = false;
            try {
                if (install) Models.install(app, voice, allowModelDownload, (percent, attempt) -> ui.post(() -> {
                    if (!destroyed && voiceBusy && screen.equals("voices") && modelStatus != null) {
                        String label = percent == 100 ? tr("Checking voice engine…") : tr("Downloading voice") + " · " + percent + "%";
                        modelStatus.setText((attempt == 2 ? tr("Retrying download") + " · " : "") + label);
                    }
                }));
                else {
                    File dir = Models.root(app, voice);
                    Models.delete(dir);
                    if (dir.exists()) throw new IOException("Voice removal failed");
                }
                success = true;
            } catch (IOException | RuntimeException e) { android.util.Log.w("Vidubl", "Voice operation failed", e); }
            boolean done = success;
            ui.post(() -> {
                voiceBusy = false;
                if (destroyed) return;
                if (done && !install && playbackVoice == voice) {
                    playbackVoice = VoiceModel.GANJI;
                    prefs.edit().remove("playbackVoice").apply();
                    speech.select(playbackVoice);
                }
                if (screen.equals("voices")) {
                    showVoices();
                    if (done && sampleOnly) playFixedVoiceSample(voice);
                }
                if (!done) error("Voice operation failed. Check the connection and available storage.");
            });
        });
    }

    private boolean persian() { return "fa".equals(prefs.getString("language", "en")); }

    private String tr(String english) { return persian() ? PersianUi.translate(english) : english; }

    private Context localizedContext() {
        Locale locale = Locale.forLanguageTag(persian() ? "fa" : "en");
        android.content.res.Configuration config = new android.content.res.Configuration(getResources().getConfiguration());
        config.setLocale(locale);
        return new ContextThemeWrapper(createConfigurationContext(config), android.R.style.Theme_Material_NoActionBar);
    }

    private void setLanguage(String language) {
        prefs.edit().putString("language", language).apply();
        showSettings();
    }

    private void setTheaterSystemBars(boolean active) {
        View decor = getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller == null) return;
            if (active) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            } else controller.show(WindowInsets.Type.systemBars());
        } else {
            decor.setSystemUiVisibility(active ? View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION : 0);
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && screen.equals("player")) setTheaterSystemBars(true);
    }

    @Override protected void onStart() {
        super.onStart();
        foreground = true;
        if (authenticated) refreshAccount(null);
        else if (BuildConfig.CLOUD_LOGIN_REQUIRED && versionChecked && !versionBlocked && !authBusy
                && CloudSignIn.token(prefs.getString("oauthVerifier", null))) startAuthentication(getIntent());
        refreshSubscriptionClock();
        if (player != null) {
            resetHealthClock(player.getCurrentPosition());
            ui.removeCallbacks(healthTick);
            ui.postDelayed(healthTick, 2_000);
        }
    }

    @Override protected void onStop() {
        accountWatchTime();
        ui.removeCallbacks(trialTick);
        ui.removeCallbacks(subscriptionTick);
        foreground = false;
        ui.removeCallbacks(healthTick);
        ui.removeCallbacks(commitSeek);
        seeks.consume();
        if (player != null) player.pause();
        if (playerView != null) playerView.setKeepScreenOn(false);
        speech.stop();
        super.onStop();
    }
    private void leaveSettings() {
        if (settingsMovie == null) { showLibrary(); return; }
        Uri previous = settingsMovie;
        settingsMovie = null;
        open(previous, settingsMovieTitle, settingsMoviePosition);
    }

    @Override public void onBackPressed() {
        if (screen.equals("film")) backToCatalog();
        else if (screen.equals("series")) showFilms();
        else if (screen.equals("films")) showLibrary();
        else if (screen.equals("subscriptions") && authenticated) showProfile();
        else if (screen.equals("profile")) showLibrary();
        else if (screen.equals("settings")) leaveSettings();
        else if (screen.equals("voices")) { if (authenticated) showProfile(); else showSettings(); }
        else if (screen.equals("tv-videos") || screen.equals("subscriptions")) showLibrary();
        else if (screen.equals("player")) {
            if (tvMode && playerView != null && playerView.isControllerFullyVisible()) {
                playerView.hideController();
                playerView.requestFocus();
            } else showLibrary();
        }
        else super.onBackPressed();
    }
    @Override protected void onDestroy(){destroyed=true;if(loginDialog!=null)loginDialog.dismiss();releasePlayer();speech.close();files.shutdownNow();super.onDestroy();}
}
