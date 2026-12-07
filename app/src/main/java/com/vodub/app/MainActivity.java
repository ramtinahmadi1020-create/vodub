package com.vodub.app;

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
    private boolean lastFailureReported;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        prefs=getSharedPreferences("vodub",MODE_PRIVATE);
        UiModeManager mode = getSystemService(UiModeManager.class);
        tvMode = (mode != null && mode.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION)
            || getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
        speech=new Speech(this,ui,this);
        if (!openIntentVideo(getIntent())) showLibrary();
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
    private void startScreen(String name,String title){
        setTheaterSystemBars(false);screen=name;generation++;modelStatus=null;root=column();root.setLayoutDirection(persian() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);root.setBackgroundColor(BG);root.setPadding(d(tvMode ? 36 : 16),d(tvMode ? 24 : 12),d(tvMode ? 36 : 16),d(tvMode ? 24 : 6));setContentView(root);
        LinearLayout top=new LinearLayout(this);top.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);top.setGravity(Gravity.CENTER_VERTICAL);
        if(!name.equals("library"))top.addView(button("Back", name.equals("settings") ? this::leaveSettings : this::showLibrary));
        TextView heading=text(title,23,FG);heading.setTypeface(Typeface.DEFAULT_BOLD);heading.setGravity(Gravity.CENTER);
        top.addView(heading,new LinearLayout.LayoutParams(0,d(52),1));
        if(name.equals("library")){Button settings=button(tvMode ? "Settings" : "⚙",this::showSettings);settings.setContentDescription(tr("Settings"));top.addView(settings);}
        add(root,top);
    }
    private LinearLayout scroll(){ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout content=column();sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));return content;}
    private void showLibrary() {
        releasePlayer();
        startScreen("library", "VoDub");
        add(root, text("Local videos · Persian subtitles · Offline narration", 14, MUTED));
        Button open = button("Open video file", () -> pick(VIDEO, "video/*"));
        add(root, open);
        if (tvMode) {
            add(root, button("Browse TV videos", this::browseTvVideos));
            add(root, text("Use the remote arrows and OK to select. Press Back to return.", 16, MUTED));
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
        if (!openIntentVideo(intent)) showLibrary();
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
            } catch (RuntimeException e) { android.util.Log.w("VoDub", "TV media query failed", e); }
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
    private void applySubs(){if(playerView!=null&&playerView.getSubtitleView()!=null)playerView.getSubtitleView().setVisibility(showSubs()?View.VISIBLE:View.INVISIBLE);if(subtitleButton!=null)subtitleButton.setText(tr(showSubs()?"Hide subs":"Show subs"));}
    private void open(Uri uri,String title,long position){
        open(uri, title, position, 0, true);
    }

    private void open(Uri uri, String title, long position, int attempt, boolean autoplay) {
        releasePlayer();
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
        if(imported)item.setSubtitleConfigurations(Collections.singletonList(new MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(sub)).setMimeType(mime).setLanguage("fa").setLabel("VoDub import").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()));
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

            @Override public void onIsPlayingChanged(boolean playing) { if (playing) syncSpeech(); }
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
                    int rank="VoDub import".equals(f.label)?4:(lang.equals("fa")||lang.startsWith("fa-")||lang.equals("fas")||lang.equals("per")||lang.equals("pes"))?3:(lang.isEmpty()||lang.equals("und"))?2:1;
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
        if (modelStatus != null && screen.equals("settings")) {
            modelStatus.setText(tr(on ? "Playing sample…" : "Installed and ready offline"));
        }
    }
    @Override public void error(String message){if(!destroyed){if(modelStatus!=null)modelStatus.setText(tr(message));Toast.makeText(this,tr(message),Toast.LENGTH_SHORT).show();}}
    private void releasePlayer(){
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
        add(content, text("Offline Persian voice", 21, FG));
        modelStatus = text("Piper Ganji is included. No internet or separate download is needed.", 14, MUTED);
        add(content, modelStatus);
        add(content, button("Play voice sample", () -> {
            modelStatus.setText(tr("Generating sample…"));
            speech.preview(SubtitleFiles.speech("سلام! حالت چطوره؟ امروز هوا خیلی خوبه… بریم قدم بزنیم؟"),
                prefs.getFloat("speed", DEFAULT_NARRATION_SPEED),
                Math.max(0.4f, prefs.getFloat("narrationGainV2", DEFAULT_NARRATION_VOLUME)));
        }));
        View spacing = new View(this);
        content.addView(spacing, new LinearLayout.LayoutParams(-1, d(16), 1));
        TextView credit = text("Developer: Ramtin Ahmadi", 13, MUTED);
        credit.setTextDirection(View.TEXT_DIRECTION_LTR);
        credit.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        add(content, credit);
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
        if (player != null) {
            resetHealthClock(player.getCurrentPosition());
            ui.removeCallbacks(healthTick);
            ui.postDelayed(healthTick, 2_000);
        }
    }

    @Override protected void onStop() {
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
        if (screen.equals("settings")) leaveSettings();
        else if (screen.equals("tv-videos")) showLibrary();
        else if (screen.equals("player")) {
            if (tvMode && playerView != null && playerView.isControllerFullyVisible()) {
                playerView.hideController();
                playerView.requestFocus();
            } else showLibrary();
        }
        else super.onBackPressed();
    }
    @Override protected void onDestroy(){destroyed=true;releasePlayer();speech.close();files.shutdownNow();super.onDestroy();}
}
