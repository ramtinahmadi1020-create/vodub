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
    private Uri movie, pendingMovie;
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
    private void startScreen(String name,String title,boolean rtl){
        screen=name;generation++;modelStatus=null;root=column();root.setLayoutDirection(rtl?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);root.setBackgroundColor(BG);root.setPadding(d(16),d(12),d(16),d(6));setContentView(root);
        LinearLayout top=new LinearLayout(this);top.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);top.setGravity(Gravity.CENTER_VERTICAL);
        if(!name.equals("library"))top.addView(button("بازگشت",this::showLibrary));
        TextView heading=text(title,23,FG);heading.setTypeface(Typeface.DEFAULT_BOLD);heading.setGravity(Gravity.CENTER);
        top.addView(heading,new LinearLayout.LayoutParams(0,d(52),1));
        if(name.equals("library")){Button settings=button("⚙",this::showSettings);settings.setContentDescription("تنظیمات");top.addView(settings);}
        add(root,top);
    }
    private LinearLayout scroll(){ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout content=column();sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));return content;}
    private boolean canRead(){return checkSelfPermission(permissionName())==PackageManager.PERMISSION_GRANTED;}
    private String permissionName(){return Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_VIDEO:Manifest.permission.READ_EXTERNAL_STORAGE;}
    private void showLibrary(){
        releasePlayer();startScreen("library","VoDub  /  کتابخانه",true);
        TextView intro=text("فیلم‌های دستگاه • زیرنویس فارسی • صدای آفلاین",14,MUTED);add(root,intro);
        add(root,button("باز کردن فایل فیلم",()->pick(VIDEO,"video/*")));
        if(!canRead())add(root,button("دسترسی به کتابخانهٔ فیلم‌ها",()->requestPermissions(new String[]{permissionName()},PERMISSION)));
        LinearLayout list=scroll(); if(!canRead()){add(list,text("برای دیدن فهرست خودکار، اجازهٔ دسترسی به فیلم‌ها را بدهید.",15,MUTED));return;}
        int ticket=generation;add(list,text("در حال خواندن کتابخانه…",15,MUTED));
        files.execute(()->{
            ArrayList<Uri> uris=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
            Uri base=MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            try(Cursor c=getContentResolver().query(base,new String[]{"_id","_display_name"},null,null,"date_added DESC")){
                if(c!=null)while(c.moveToNext()){uris.add(ContentUris.withAppendedId(base,c.getLong(0)));names.add(c.getString(1));}
            }catch(RuntimeException ignored){}
            ui.post(()->{if(destroyed||ticket!=generation)return;list.removeAllViews();if(uris.isEmpty())add(list,text("فیلمی در کتابخانه پیدا نشد.",15,MUTED));
                for(int i=0;i<uris.size();i++){
                    Uri uri=uris.get(i);String title=names.get(i)==null?"فیلم":names.get(i);
                    Button row=button("▶  "+title,()->open(uri,title,0));row.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);add(list,row);
                }
            });
        });
    }
    private void pick(int request,String mime){
        Intent it=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE);
        it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(it,request);}catch(ActivityNotFoundException e){error("فایل‌گزین در دسترس نیست.");}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==PERMISSION&&screen.equals("library"))showLibrary();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==EXPORT){
            byte[] bytes=exportData;exportData=null;
            if(bytes!=null&&result==RESULT_OK&&data!=null&&data.getData()!=null){
                Uri output=data.getData();files.execute(()->{
                    try(OutputStream out=getContentResolver().openOutputStream(output,"w")){
                        if(out==null)throw new IOException("Cannot open output");out.write(bytes);ui.post(()->error("زیرنویس ذخیره شد."));
                    }catch(IOException|RuntimeException e){ui.post(()->error("ذخیرهٔ زیرنویس ناموفق بود."));}
                });
            }
            return;
        }
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(request==VIDEO){open(uri,name(uri),0);return;}
        if(request!=SUBTITLE||pendingMovie==null||!pendingMovie.equals(movie)||player==null)return;
        Uri target=pendingMovie;String title=pendingTitle;long position=player.getCurrentPosition();int ticket=generation;
        status.setText("در حال بررسی زیرنویس…");
        files.execute(()->{
            File dir=new File(getFilesDir(),"subtitles"), tmp=null;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                SubtitleFiles.Document doc=SubtitleFiles.read(in);dir.mkdirs();tmp=File.createTempFile("import-",".tmp",dir);
                try(FileOutputStream out=new FileOutputStream(tmp)){out.write(doc.data);}
                File destination=new File(dir,key(target));if(!tmp.renameTo(destination))throw new IOException("Cannot save subtitle");
                prefs.edit().putString("mime:"+key(target),doc.type).apply();
                ui.post(()->{if(!destroyed&&ticket==generation)open(target,title,position);});
            }catch(IOException|RuntimeException e){ui.post(()->{if(!destroyed&&ticket==generation)status.setText("زیرنویس باز نشد؛ SRT، ASS/SSA یا WebVTT متنی انتخاب کنید.");});}
            finally{if(tmp!=null)tmp.delete();}
        });
    }
    private String name(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)return c.getString(0);}catch(RuntimeException ignored){}return "فیلم";}
    private static String key(Uri uri){return UUID.nameUUIDFromBytes(uri.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
    private boolean showSubs(){return prefs.getBoolean("display",true);}
    private boolean readSubs(){return prefs.getBoolean("speech",true);}
    private Models.Voice voice(){try{Models.Voice v=Models.Voice.valueOf(prefs.getString("voice",""));return Models.ready(this,v)?v:null;}catch(IllegalArgumentException e){return null;}}
    private void applySubs(){if(playerView!=null&&playerView.getSubtitleView()!=null)playerView.getSubtitleView().setVisibility(showSubs()?View.VISIBLE:View.INVISIBLE);if(subtitleButton!=null)subtitleButton.setText(showSubs()?"مخفی کردن متن":"نمایش متن");}
    private void open(Uri uri,String title,long position){
        releasePlayer();movie=uri;movieTitle=title;startScreen("player",title,false);
        LinearLayout tools=new LinearLayout(this);Button more=button("⋮",()->{});more.setContentDescription("منوی فیلم");more.setOnClickListener(v->movieMenu(more));tools.addView(more);
        subtitleButton=button("",()->{prefs.edit().putBoolean("display",!showSubs()).apply();applySubs();});tools.addView(subtitleButton);
        tools.addView(button("تنظیمات",this::showSettings));add(root,tools);
        status=text("در حال آماده‌سازی فیلم و زیرنویس…",13,MUTED);status.setTextDirection(View.TEXT_DIRECTION_RTL);add(root,status);
        playerView=new PlayerView(this);playerView.setBackgroundColor(Color.BLACK);playerView.setShowSubtitleButton(false);root.addView(playerView,new LinearLayout.LayoutParams(-1,0,1));
        player=new ExoPlayer.Builder(this).build();playerView.setPlayer(player);applySubs();
        player.setAudioAttributes(new androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
        player.setHandleAudioBecomingNoisy(true);
        File sub=new File(new File(getFilesDir(),"subtitles"),key(uri));String mime=prefs.getString("mime:"+key(uri),null);
        boolean imported=sub.isFile()&&mime!=null;
        MediaItem.Builder item=new MediaItem.Builder().setUri(uri);
        if(imported)item.setSubtitleConfigurations(Collections.singletonList(new MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(sub)).setMimeType(mime).setLanguage("fa").setLabel("VoDub import").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()));
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredTextLanguages("fa","fas","per","pes","und").setSelectUndeterminedTextLanguage(true).build());
        player.addListener(new Player.Listener(){
            public void onCues(CueGroup group){cues=group;syncSpeech();}
            public void onIsPlayingChanged(boolean playing){if(!playing){speech.stop();lastCueTime=Long.MIN_VALUE;}else syncSpeech();}
            public void onPositionDiscontinuity(Player.PositionInfo old,Player.PositionInfo next,int reason){speech.stop();lastCueTime=Long.MIN_VALUE;lastCue="";cues=CueGroup.EMPTY_TIME_ZERO;}
            public void onTracksChanged(Tracks tracks){
                if(player==null)return;Tracks.Group best=null;int index=-1,score=-1;
                for(Tracks.Group g:tracks.getGroups())if(g.getType()==C.TRACK_TYPE_TEXT)for(int i=0;i<g.length;i++)if(g.isTrackSupported(i)){
                    Format f=g.getTrackFormat(i);String lang=f.language==null?"":f.language.toLowerCase(Locale.ROOT);
                    int rank="VoDub import".equals(f.label)?4:(lang.equals("fa")||lang.startsWith("fa-")||lang.equals("fas")||lang.equals("per")||lang.equals("pes"))?3:(lang.isEmpty()||lang.equals("und"))?2:1;
                    if(rank>score){best=g;index=i;score=rank;}
                }
                if(best==null){status.setText("ترک زیرنویس پشتیبانی‌شده یافت نشد؛ از ⋮ زیرنویس وارد کنید.");return;}
                if(!best.isTrackSelected(index))player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setOverrideForType(new TrackSelectionOverride(best.getMediaTrackGroup(),index)).build());
                status.setText((score==4?"زیرنویس واردشده": "زیرنویس داخلی")+(voice()==null?" • برای خواندن، ابتدا مدل فارسی دانلود کنید.":" • آمادهٔ پخش"));
            }
            public void onPlayerError(PlaybackException e){status.setText("این فیلم پخش نشد. قالب، کدک یا دسترسی فایل را بررسی کنید.");speech.stop();}
        });
        speech.warm(voice());duck(false);player.setMediaItem(item.build(),position);player.prepare();player.play();
    }
    private void movieMenu(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor);menu.getMenu().add("وارد کردن زیرنویس").setOnMenuItemClickListener(i->{pendingMovie=movie;pendingTitle=movieTitle;pick(SUBTITLE,"*/*");return true;});
        if(prefs.contains("mime:"+key(movie)))menu.getMenu().add("بازگشت به زیرنویس داخلی").setOnMenuItemClickListener(i->{prefs.edit().remove("mime:"+key(movie)).apply();new File(new File(getFilesDir(),"subtitles"),key(movie)).delete();open(movie,movieTitle,player.getCurrentPosition());return true;});
        menu.getMenu().add("استخراج زیرنویس داخلی به SRT").setOnMenuItemClickListener(i->{exportSubtitle();return true;});
        menu.show();
    }
    private void exportSubtitle(){
        Uri uri=movie;String title=movieTitle;int ticket=generation;
        status.setText("در حال استخراج زیرنویس داخلی…");
        files.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                byte[] data=MkvSubtitles.extract(in);
                ui.post(()->{
                    if(destroyed||ticket!=generation)return;
                    status.setText("زیرنویس استخراج شد؛ محل ذخیره را انتخاب کنید.");exportData=data;
                    Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/x-subrip").putExtra(Intent.EXTRA_TITLE,title.replaceFirst("\\.[^.]+$","")+".srt");
                    try{startActivityForResult(save,EXPORT);}catch(ActivityNotFoundException e){exportData=null;error("فایل‌گزین در دسترس نیست.");}
                });
            }catch(IOException|RuntimeException e){ui.post(()->{if(!destroyed&&ticket==generation)status.setText("ترک متنی قابل استخراج در این فایل MKV پیدا نشد.");});}
        });
    }
    private void syncSpeech(){
        if(player==null||!player.isPlaying()||!readSubs())return;
        StringBuilder line=new StringBuilder();for(Cue cue:cues.cues)if(cue.text!=null){if(line.length()>0)line.append(' ');line.append(cue.text);}
        String words=SubtitleFiles.speech(line.toString());
        if(cues.presentationTimeUs==lastCueTime&&words.equals(lastCue))return;
        lastCueTime=cues.presentationTimeUs;lastCue=words;
        speech.say(voice(),words,prefs.getFloat("speed",1f),prefs.getFloat("voiceVolume",1f));
    }
    @Override public void duck(boolean on){if(player!=null)player.setVolume((on?prefs.getFloat("duck",0.45f):1f)*prefs.getFloat("movieVolume",1f));}
    @Override public void error(String message){if(!destroyed)Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    private void releasePlayer(){
        speech.stop();if(playerView!=null){playerView.setPlayer(null);playerView=null;}
        if(player!=null){ExoPlayer old=player;player=null;old.release();}
        cues=CueGroup.EMPTY_TIME_ZERO;lastCueTime=Long.MIN_VALUE;lastCue="";subtitleButton=null;
    }
    private void toggle(LinearLayout list,String title,String key,boolean def){Switch s=new Switch(this);s.setText(title);s.setTextColor(FG);s.setChecked(prefs.getBoolean(key,def));s.setPadding(0,d(10),0,d(10));s.setOnCheckedChangeListener((b,v)->prefs.edit().putBoolean(key,v).apply());add(list,s);}
    private void slider(LinearLayout list,String title,String key,float min,float max,float def){
        TextView label=text(title+"  "+Math.round(prefs.getFloat(key,def)*100)+"٪",15,FG);add(list,label);
        SeekBar bar=new SeekBar(this);bar.setMax(100);bar.setProgress(Math.round((prefs.getFloat(key,def)-min)*100/(max-min)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int n,boolean user){float value=min+(max-min)*n/100f;label.setText(title+"  "+Math.round(value*100)+"٪");if(user)prefs.edit().putFloat(key,value).apply();}});add(list,bar);
    }
    private void showSettings(){
        releasePlayer();startScreen("settings","تنظیمات",true);LinearLayout content=scroll();
        toggle(content,"نمایش متن زیرنویس", "display",true);toggle(content,"خواندن زیرنویس فارسی", "speech",true);
        slider(content,"سرعت گوینده","speed",0.65f,1.7f,1f);slider(content,"بلندی صدای گوینده","voiceVolume",0,1,1);slider(content,"بلندی صدای فیلم","movieVolume",0,1,1);slider(content,"صدای فیلم هنگام خواندن","duck",0,1,0.45f);
        add(content,text("مدل‌های آفلاین فارسی",21,FG));add(content,text("هیچ مدلی خودکار دانلود نمی‌شود. سطح‌ها نام بسته‌اند؛ صدا و سبک گوینده متفاوت است.",14,MUTED));
        modelStatus=text(installing?"در حال دانلود…":"منبع: انتشار رسمی sherpa-onnx / Piper",14,MUTED);add(content,modelStatus);
        for(Models.Voice v:Models.Voice.values()){
            boolean ready=Models.ready(this,v);
            String label=v.title+" • "+v.name.replace("vits-piper-fa_IR-", "")+" • "+String.format(Locale.ROOT,"%.1f MB",v.bytes/1_000_000f);
            add(content,button(label+(ready?(voice()==v?" ✓ فعال":" • انتخاب"):" • دانلود"),()->{if(installing)return;if(Models.ready(this,v)){prefs.edit().putString("voice",v.name()).apply();showSettings();}else confirm(v,label);}));
            if(ready)add(content,button("شنیدن نمونهٔ "+v.title,()->speech.say(v,"سلام. این یک نمونه از صدای فارسی برنامهٔ وی دوب است.",prefs.getFloat("speed",1f),prefs.getFloat("voiceVolume",1f))));
            if(ready)add(content,button("حذف "+v.title,()->{if(installing)return;new AlertDialog.Builder(this).setMessage("مدل حذف شود؟").setNegativeButton("لغو",null).setPositiveButton("حذف",(a,b)->{speech.stop();Models.delete(Models.root(this,v));if(v.name().equals(prefs.getString("voice","")))prefs.edit().remove("voice").apply();showSettings();}).show();}));
        }
    }
    private void confirm(Models.Voice v,String label){new AlertDialog.Builder(this).setTitle("دانلود مدل فارسی").setMessage(label).setNegativeButton("لغو",null).setPositiveButton("دانلود",(a,b)->download(v)).show();}
    private void download(Models.Voice v){
        if(installing)return;installing=true;modelStatus.setText("دریافت مدل…");
        downloads.execute(()->{
            Exception failure=null;try{Models.install(getApplicationContext(),v,p->ui.post(()->{if(!destroyed&&modelStatus!=null)modelStatus.setText(p==100?"در حال اعتبارسنجی و نصب…":"دانلود: "+p+"٪");}));}catch(Exception e){failure=e;}
            Exception result=failure;ui.post(()->{installing=false;if(result==null)prefs.edit().putString("voice",v.name()).apply();if(destroyed)return;if(screen.equals("settings"))showSettings();if(result!=null)error("نصب مدل ناموفق بود. اینترنت، فضای ذخیره و محدودیت ۵۰۰ مگابایت را بررسی کنید.");else error("مدل نصب و فعال شد.");});
        });
    }
    @Override protected void onStop(){if(player!=null)player.pause();speech.stop();super.onStop();}
    @Override public void onBackPressed(){if(!screen.equals("library"))showLibrary();else super.onBackPressed();}
    @Override protected void onDestroy(){destroyed=true;releasePlayer();speech.close();files.shutdownNow();downloads.shutdown();super.onDestroy();}
}
