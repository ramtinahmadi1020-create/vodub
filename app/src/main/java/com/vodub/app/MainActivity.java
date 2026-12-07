package com.vodub.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.common.text.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.ui.PlayerView;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

@UnstableApi
public final class MainActivity extends Activity implements Speech.Host {
    private static final int VIDEO=10,SUBTITLE=11,PERMISSION=12,EXPORT=13;
    private static final int BG=0xff101114, CARD=0xff1e2025, FG=0xfff4f4f5, MUTED=0xffb2b4bf;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService files=Executors.newSingleThreadExecutor();
    private final ExecutorService downloads=Executors.newSingleThreadExecutor();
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
    private boolean installing,destroyed;
    private int generation;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        prefs=getSharedPreferences("vodub",MODE_PRIVATE);speech=new Speech(this,ui,this);showLibrary();
    }
    private int d(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int sp,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);return t;}
    private GradientDrawable panel(int color,int radius){GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(d(radius));bg.setStroke(d(1),0xff36383e);return bg;}
    private Button button(String value,Runnable action){Button b=new Button(this);b.setText(value);b.setAllCaps(false);b.setTextColor(FG);b.setTextSize(13);b.setBackground(panel(CARD,12));b.setMinWidth(d(52));b.setMinimumHeight(d(46));b.setPadding(d(9),0,d(9),0);b.setOnClickListener(v->action.run());return b;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void add(LinearLayout parent,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=d(10);parent.addView(v,p);}
    private void startScreen(String name,String title){
        setTheaterSystemBars(false);screen=name;generation++;modelStatus=null;root=column();root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);root.setBackgroundColor(BG);root.setPadding(d(16),d(12),d(16),d(6));setContentView(root);
        LinearLayout top=new LinearLayout(this);top.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);top.setGravity(Gravity.CENTER_VERTICAL);
        if(!name.equals("library"))top.addView(button("Back",this::leaveSettings));
        TextView heading=text(title,23,FG);heading.setTypeface(Typeface.DEFAULT_BOLD);heading.setGravity(Gravity.CENTER);
        top.addView(heading,new LinearLayout.LayoutParams(0,d(52),1));
        if(name.equals("library")){Button settings=button("⚙",this::showSettings);settings.setContentDescription("Settings");top.addView(settings);}
        add(root,top);
    }
    private LinearLayout scroll(){ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout content=column();sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));return content;}
    private boolean canRead(){return checkSelfPermission(permissionName())==PackageManager.PERMISSION_GRANTED;}
    private String permissionName(){return Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_VIDEO:Manifest.permission.READ_EXTERNAL_STORAGE;}
    private void showLibrary(){
        releasePlayer();startScreen("library","VoDub / Library");
        TextView intro=text("Local videos · Persian subtitles · Offline narration",14,MUTED);add(root,intro);
        add(root,button("Open video file",()->pick(VIDEO,"video/*")));
        if(!canRead())add(root,button("Allow video library access",()->requestPermissions(new String[]{permissionName()},PERMISSION)));
        LinearLayout list=scroll(); if(!canRead()){add(list,text("Allow video access to see your library. You can also open a file directly.",15,MUTED));return;}
        int ticket=generation;add(list,text("Loading your library…",15,MUTED));
        files.execute(()->{
            ArrayList<Uri> uris=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
            Uri base=MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            try(Cursor c=getContentResolver().query(base,new String[]{"_id","_display_name"},null,null,"date_added DESC")){
                if(c!=null)while(c.moveToNext()){uris.add(ContentUris.withAppendedId(base,c.getLong(0)));names.add(c.getString(1));}
            }catch(RuntimeException ignored){}
            ui.post(()->{if(destroyed||ticket!=generation)return;list.removeAllViews();if(uris.isEmpty())add(list,text("No videos found.",15,MUTED));
                for(int i=0;i<uris.size();i++){
                    Uri uri=uris.get(i);String title=names.get(i)==null?"Video":names.get(i);
                    Button row=button("▶  "+title,()->open(uri,title,0));row.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);add(list,row);
                }
            });
        });
    }
    private void pick(int request,String mime){
        Intent it=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE);
        it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(it,request);}catch(ActivityNotFoundException e){error("The system file picker is unavailable.");}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==PERMISSION&&screen.equals("library"))showLibrary();}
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
        status.setText("Checking subtitle file…");
        files.execute(()->{
            File dir=new File(getFilesDir(),"subtitles"), tmp=null;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                SubtitleFiles.Document doc=SubtitleFiles.read(in);dir.mkdirs();tmp=File.createTempFile("import-",".tmp",dir);
                try(FileOutputStream out=new FileOutputStream(tmp)){out.write(doc.data);}
                File destination=new File(dir,key(target));if(!tmp.renameTo(destination))throw new IOException("Cannot save subtitle");
                prefs.edit().putString("mime:"+key(target),doc.type).apply();
                ui.post(()->{if(!destroyed&&ticket==generation)open(target,title,position);});
            }catch(IOException|RuntimeException e){ui.post(()->{if(!destroyed&&ticket==generation)status.setText("Could not open subtitles. Choose a text SRT, ASS/SSA, or WebVTT file.");});}
            finally{if(tmp!=null)tmp.delete();}
        });
    }
    private String name(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)return c.getString(0);}catch(RuntimeException ignored){}return "Video";}
    private static String key(Uri uri){return UUID.nameUUIDFromBytes(uri.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
    private boolean showSubs(){return prefs.getBoolean("display",true);}
    private boolean readSubs(){return prefs.getBoolean("speech",true);}
    private void applySubs(){if(playerView!=null&&playerView.getSubtitleView()!=null)playerView.getSubtitleView().setVisibility(showSubs()?View.VISIBLE:View.INVISIBLE);if(subtitleButton!=null)subtitleButton.setText(showSubs()?"Hide subs":"Show subs");}
    private void open(Uri uri,String title,long position){
        releasePlayer();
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

        playerView = new PlayerView(this);
        playerView.setShowSubtitleButton(false);
        playerView.setControllerHideOnTouch(true);
        playerView.setControllerShowTimeoutMs(0);
        theater.addView(playerView, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout overlay = column();
        overlay.setBackgroundColor(0xc0101114);
        overlay.setPadding(d(8), d(4), d(8), d(4));
        theater.addView(overlay, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        LinearLayout tools = new LinearLayout(this);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        Button more = button("⋮", () -> {});
        more.setContentDescription("Video options");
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
        status = text("Preparing video and subtitles…", 12, MUTED);
        status.setMaxLines(2);
        overlay.addView(status);
        playerView.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener) overlay::setVisibility);
        overlay.setVisibility(View.GONE);
        DefaultRenderersFactory renderers = new DefaultRenderersFactory(this).setEnableDecoderFallback(true);
        player = new ExoPlayer.Builder(this, renderers).build();
        playerView.setPlayer(player);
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
                int state = source.getPlaybackState();
                playerView.setKeepScreenOn(source.getPlayWhenReady()
                    && (state == Player.STATE_READY || state == Player.STATE_BUFFERING));
            }

            @Override public void onIsPlayingChanged(boolean playing) { if (playing) syncSpeech(); }
            @Override public void onPlayWhenReadyChanged(boolean playing, int reason) {
                if (!playing) { speech.stop(); lastCueTime=Long.MIN_VALUE; }
            }
            public void onPositionDiscontinuity(Player.PositionInfo old,Player.PositionInfo next,int reason){speech.stop();lastCueTime=Long.MIN_VALUE;lastCue="";cues=CueGroup.EMPTY_TIME_ZERO;}
            public void onTracksChanged(Tracks tracks){
                if(player==null)return;Tracks.Group best=null;int index=-1,score=-1;
                for(Tracks.Group g:tracks.getGroups())if(g.getType()==C.TRACK_TYPE_TEXT)for(int i=0;i<g.length;i++)if(g.isTrackSupported(i)){
                    Format f=g.getTrackFormat(i);String lang=f.language==null?"":f.language.toLowerCase(Locale.ROOT);
                    int rank="VoDub import".equals(f.label)?4:(lang.equals("fa")||lang.startsWith("fa-")||lang.equals("fas")||lang.equals("per")||lang.equals("pes"))?3:(lang.isEmpty()||lang.equals("und"))?2:1;
                    if(rank>score){best=g;index=i;score=rank;}
                }
                if(best==null){status.setText("No supported subtitle track. Import one from the video menu.");return;}
                if(!best.isTrackSelected(index))player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setOverrideForType(new TrackSelectionOverride(best.getMediaTrackGroup(),index)).build());
                status.setText((score==4?"Imported subtitles": "Embedded subtitles")+(!Models.ready(MainActivity.this)?" · Download the voice in Settings for narration.":" · Ready for narration"));
            }
            public void onPlayerError(PlaybackException e){playerView.showController();status.setText("This video could not play. Check its format, codecs, and file access.");speech.stop();}
        });
        speech.warm();
        duck(false);
        player.setMediaItem(item.build(),position);
        player.prepare();
        player.play();
        playerView.hideController();
    }
    private void movieMenu(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor);menu.getMenu().add("Import subtitle file").setOnMenuItemClickListener(i->{pendingMovie=movie;pendingTitle=movieTitle;pick(SUBTITLE,"*/*");return true;});
        if(prefs.contains("mime:"+key(movie)))menu.getMenu().add("Use embedded subtitles").setOnMenuItemClickListener(i->{prefs.edit().remove("mime:"+key(movie)).apply();new File(new File(getFilesDir(),"subtitles"),key(movie)).delete();open(movie,movieTitle,player.getCurrentPosition());return true;});
        menu.getMenu().add("Export embedded subtitles as SRT").setOnMenuItemClickListener(i->{exportSubtitle();return true;});
        menu.show();
    }
    private void exportSubtitle(){
        Uri uri=movie;String title=movieTitle;int ticket=generation;
        status.setText("Extracting embedded subtitles…");
        files.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                byte[] data=MkvSubtitles.extract(in);
                ui.post(()->{
                    if(destroyed||ticket!=generation)return;
                    status.setText("Subtitles extracted. Choose where to save them.");exportData=data;
                    Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/x-subrip").putExtra(Intent.EXTRA_TITLE,title.replaceFirst("\\.[^.]+$","")+".srt");
                    try{startActivityForResult(save,EXPORT);}catch(ActivityNotFoundException e){exportData=null;error("The system file picker is unavailable.");}
                });
            }catch(IOException|RuntimeException e){ui.post(()->{if(!destroyed&&ticket==generation)status.setText("No extractable text track was found in this MKV.");});}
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
        speech.narrate(words, prefs.getFloat("speed",0.92f), prefs.getFloat("narrationGainV2", NarrationGain.DEFAULT));
    }
    @Override public void duck(boolean on) {
        if (player != null) player.setVolume((on ? prefs.getFloat("duck",0.45f) : 1f) * prefs.getFloat("movieVolume",1f));
        if (modelStatus != null && screen.equals("settings")) {
            modelStatus.setText(on ? "Playing sample…" : "Installed and ready offline");
        }
    }
    @Override public void error(String message){if(!destroyed){if(modelStatus!=null)modelStatus.setText(message);Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}}
    private void releasePlayer(){
        speech.stop();if(playerView!=null){playerView.setPlayer(null);playerView=null;}
        if(player!=null){ExoPlayer old=player;player=null;old.release();}
        cues=CueGroup.EMPTY_TIME_ZERO;lastCueTime=Long.MIN_VALUE;lastCue="";subtitleButton=null;
    }
    private void toggle(LinearLayout list,String title,String key,boolean def){Switch s=new Switch(this);s.setText(title);s.setTextColor(FG);s.setChecked(prefs.getBoolean(key,def));s.setPadding(0,d(10),0,d(10));s.setOnCheckedChangeListener((b,v)->prefs.edit().putBoolean(key,v).apply());add(list,s);}
    private void slider(LinearLayout list,String title,String key,float min,float max,float def){
        TextView label=text(title+"  "+Math.round(prefs.getFloat(key,def)*100)+"%",15,FG);add(list,label);
        SeekBar bar=new SeekBar(this);bar.setMax(100);bar.setProgress(Math.round((prefs.getFloat(key,def)-min)*100/(max-min)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int n,boolean user){float value=min+(max-min)*n/100f;label.setText(title+"  "+Math.round(value*100)+"%");if(user)prefs.edit().putFloat(key,value).apply();}});add(list,bar);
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
        toggle(content, "Show subtitle text", "display", true);
        toggle(content, "Read Persian subtitles aloud", "speech", true);
        slider(content, "Narration speed", "speed", 0.65f, 1.5f, 0.92f);
        slider(content, "Narration volume", "narrationGainV2", 0, NarrationGain.MAX, NarrationGain.DEFAULT);
        slider(content, "Movie volume", "movieVolume", 0, 1, 1);
        slider(content, "Movie volume during narration", "duck", 0, 1, 0.45f);
        add(content, text("Offline Persian voice", 21, FG));
        add(content, text("One-time download. Playback and narration run locally after installation.", 14, MUTED));
        boolean ready = Models.ready(this);
        String description = "Piper Ganji · male Persian voice · 67.2 MB";
        modelStatus = text(installing ? "Download in progress…" : ready ? "Installed and ready offline" : description, 14, MUTED);
        add(content, modelStatus);
        if (!ready && !installing) {
            add(content, button("Download Persian voice", () -> new AlertDialog.Builder(this)
                .setTitle("Download Persian voice?")
                .setMessage(description)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Download", (dialog, which) -> downloadVoice()).show()));
        } else if (ready) {
            add(content, button("Play voice sample", () -> {
                modelStatus.setText("Generating sample…");
                speech.preview(SubtitleFiles.speech("سلام! حالت چطوره؟ امروز هوا خیلی خوبه… بریم قدم بزنیم؟"),
                    prefs.getFloat("speed", 0.92f), Math.max(0.4f, prefs.getFloat("narrationGainV2", NarrationGain.DEFAULT)));
            }));
            add(content, button("Remove voice", () -> new AlertDialog.Builder(this)
                .setTitle("Remove installed voice?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> {
                    speech.unload();
                    Models.delete(Models.root(this));
                    showSettings();
                }).show()));
        }
    }

    private void downloadVoice() {
        if (installing) return;
        installing = true;
        modelStatus.setText("Starting download…");
        downloads.execute(() -> {
            Exception failure = null;
            try {
                Models.install(getApplicationContext(), percent -> ui.post(() -> {
                    if (!destroyed && modelStatus != null) {
                        modelStatus.setText(percent == 100 ? "Verifying and installing…" : "Downloading: " + percent + "%");
                    }
                }));
            } catch (Exception e) {
                android.util.Log.e("VoDub", "Voice install failed", e);
                failure = e;
            }
            boolean installed = failure == null;
            ui.post(() -> {
                installing = false;
                if (destroyed) return;
                if (screen.equals("settings")) showSettings();
                error(installed ? "Persian voice installed." : "Voice installation failed. Check the connection and free space, then retry.");
            });
        });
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

    @Override protected void onStop() {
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
        else if (screen.equals("player")) showLibrary();
        else super.onBackPressed();
    }
    @Override protected void onDestroy(){destroyed=true;releasePlayer();speech.close();files.shutdownNow();downloads.shutdown();super.onDestroy();}
}
