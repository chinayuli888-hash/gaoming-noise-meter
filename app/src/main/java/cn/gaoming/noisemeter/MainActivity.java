package cn.gaoming.noisemeter;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.webkit.*;
import android.widget.Toast;
import android.widget.FrameLayout;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import org.json.*;
import java.io.*;

public final class MainActivity extends Activity {
    private WebView web;
    private boolean checkingRelease;
    private int releaseAttempt;
    private final ScheduledThreadPoolExecutor releaseWorker=new ScheduledThreadPoolExecutor(1);
    private Future<?> releaseQuery;
    private final Runnable releaseTimeout=()->{
        if(releaseQuery!=null) releaseQuery.cancel(true);
        finishReleaseCheck(releaseAttempt,"连接超时，可重试或打开发行页",true);
    };
    private String installedVersion;
    private MediaPlayer player;
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile String playingFile="";
    private volatile boolean playing;
    private volatile int position,duration;
    private String exportRequest="";
    private boolean preparingExport;
    private static final ExecutorService clipTasks=Executors.newSingleThreadExecutor();
    private final Runnable progress=new Runnable(){
        public void run() {
            if(player==null || !playing) return;
            try { position=player.getCurrentPosition(); } catch(IllegalStateException ignored) {return;}
            main.postDelayed(this,180);
        }
    };
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved); Meter.init(this);
        try { installedVersion=getPackageManager().getPackageInfo(getPackageName(),0).versionName; }
        catch(PackageManager.NameNotFoundException impossible) { throw new IllegalStateException(impossible); }
        if(saved!=null) exportRequest=saved.getString("exportRequest","");
        try { web=new WebView(this); }
        catch(RuntimeException unavailable) {
            new AlertDialog.Builder(this).setTitle("需要 Android 系统 WebView")
                .setMessage(getString(R.string.webview_required, getString(R.string.app_name)))
                .setCancelable(false).setNegativeButton("关闭",(d,w)->finish())
                .setPositiveButton("系统应用设置",(d,w)->{
                    startActivity(new Intent(Settings.ACTION_APPLICATION_SETTINGS)); finish();
                }).show();
            return;
        }
        web.setBackgroundColor(Color.rgb(18,22,25));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
        });
        web.addJavascriptInterface(new Bridge(),"MeterApp");
        FrameLayout viewport=new FrameLayout(this);
        viewport.setBackgroundColor(Color.rgb(18,22,25));
        viewport.addView(web,new FrameLayout.LayoutParams(-1,-1));
        if(Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            viewport.setOnApplyWindowInsetsListener((view,insets)->{
                android.graphics.Insets bars=insets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                int keyboard=insets.getInsets(WindowInsets.Type.ime()).bottom;
                view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,keyboard));
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(viewport);
        viewport.requestApplyInsets();
        web.loadUrl("file:///android_asset/index.html");
    }
    private void say(String text) { Toast.makeText(this,text,Toast.LENGTH_SHORT).show(); }
    private void begin() {
        if(!"idle".equals(Meter.mode)) return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},11); return;
        }
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED && !Meter.prefs.getBoolean("noticeAsked",false)) {
            Meter.prefs.edit().putBoolean("noticeAsked",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},12); return;
        }
        releasePlayer(); Meter.error=""; Meter.mode="starting";
        try { startForegroundService(new Intent(this,MonitorService.class)); }
        catch(RuntimeException e) { Meter.mode="idle"; Meter.error="请回到测量页重新启动监测。"; }
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results) {
        super.onRequestPermissionsResult(code,names,results);
        if(code==12) { begin(); return; }
        if(code!=11) return;
        if(results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED) { begin(); return; }
        Meter.error="需要麦克风权限才能开始测量。";
        if(!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))
            new AlertDialog.Builder(this).setTitle("麦克风权限").setMessage("请在应用权限中开启麦克风。")
              .setNegativeButton("取消",null).setPositiveButton("打开权限设置",(d,w)->startActivity(
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))).show();
    }
    private void releasePlayer() {
        main.removeCallbacks(progress);
        if(player!=null) { player.release(); player=null; }
        playing=false; Meter.playback=false; playingFile=""; position=duration=0;
    }
    private void playFile(String name) {
        File f=Meter.clip(name); if(f==null){ say("片段已不存在"); return; }
        try {
            if(name.equals(playingFile) && player!=null) {
                if(playing) { player.pause(); position=player.getCurrentPosition(); playing=false; Meter.playback=false; main.removeCallbacks(progress); }
                else { Meter.playback=true; player.start(); playing=true; progress.run(); }
                return;
            }
            releasePlayer(); player=new MediaPlayer();
            player.setDataSource(f.getAbsolutePath()); player.prepare();
            player.setOnCompletionListener(mp->releasePlayer());
            player.setOnErrorListener((mp,w,e)->{releasePlayer();say("无法播放片段");return true;});
            duration=player.getDuration(); playingFile=name; Meter.playback=true;
            player.start(); playing=true; progress.run();
        } catch(Exception e) { releasePlayer(); say("无法播放这个片段"); }
    }
    private void exportClips(String[] names) {
        if(preparingExport || !exportRequest.isEmpty()) { say("请先完成本次导出"); return; }
        preparingExport=true;
        clipTasks.execute(()->{
            File request=null;
            try {
                File[] sources=ClipExport.resolve(names);
                request=File.createTempFile("wav-selection-", ".txt",getCacheDir());
                try(BufferedWriter writer=new BufferedWriter(new FileWriter(request))) {
                    for(File source:sources) { writer.write(source.getName()); writer.newLine(); }
                }
                File manifest=request;
                String time=new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT)
                    .format(new Date(ClipExport.timestamp(sources[0])));
                String title=(sources.length>1?"高明声测-合并"+sources.length+"段-":"高明声测-")+time+".wav";
                runOnUiThread(()->{
                    preparingExport=false;
                    if(isFinishing() || isDestroyed()) { manifest.delete(); return; }
                    exportRequest=manifest.getName();
                    Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("audio/wav").putExtra(Intent.EXTRA_TITLE,title);
                    try { startActivityForResult(intent,20); }
                    catch(ActivityNotFoundException e) { manifest.delete(); exportRequest=""; say("未找到系统文件选择器"); }
                });
            } catch(IOException e) {
                if(request!=null) request.delete();
                runOnUiThread(()->{ preparingExport=false; say("无法导出："+e.getMessage()); });
            }
        });
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putString("exportRequest",exportRequest); super.onSaveInstanceState(out);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=20 || exportRequest.isEmpty()) return;
        File manifest=new File(getCacheDir(),exportRequest); exportRequest="";
        if(result!=RESULT_OK || data==null || data.getData()==null) { manifest.delete(); return; }
        Uri destination=data.getData();
        clipTasks.execute(()->{
            try {
                List<String> names=new ArrayList<>();
                try(BufferedReader in=new BufferedReader(new FileReader(manifest))) {
                    String line;
                    while((line=in.readLine())!=null) names.add(line);
                }
                File[] sources=ClipExport.resolve(names.toArray(new String[0]));
                long bytes=ClipExport.payloadBytes(sources);
                try(OutputStream out=getContentResolver().openOutputStream(destination,"wt")) {
                    if(out==null) throw new IOException("无法写入目标位置");
                    ClipExport.write(sources,bytes,out);
                }
                runOnUiThread(()->say(sources.length==1?"WAV 录音已导出":"已合并导出 "+sources.length+" 段录音"));
            } catch(IOException | SecurityException e) {
                runOnUiThread(()->say("导出失败，请检查所选片段、目标位置和剩余空间"));
            } finally { manifest.delete(); }
        });
    }
    private void confirmDelete(File[] files,boolean all) {
        if(files.length==0) { say("暂无可删除的录音"); return; }
        String message=all?"将删除当前已保存的 "+files.length+" 段录音，删除后无法恢复。":"删除后无法恢复。";
        new AlertDialog.Builder(this).setTitle(all?"清空全部录音？":"删除这段录音？")
            .setMessage(message).setNegativeButton("取消",null).setPositiveButton(all?"清空全部":"删除",(d,w)->{
                for(File file:files) if(file.getName().equals(playingFile)) { releasePlayer(); break; }
                clipTasks.execute(()->{
                    int failed=0;
                    for(File file:files) if(!Meter.deleteClip(file)) failed++;
                    synchronized(Meter.audio){ Meter.audio.revision++; }
                    int remaining=failed;
                    runOnUiThread(()->say(remaining>0?"有 "+remaining+" 段未能删除，请重试":"录音已删除"));
                });
            }).show();
    }
    private void checkRelease() {
        if(checkingRelease) return;
        checkingRelease=true;
        int attempt=++releaseAttempt;
        releaseWorker.setRemoveOnCancelPolicy(true);
        main.postDelayed(releaseTimeout,15000);
        releaseQuery=releaseWorker.submit(()->{
            String message;
            boolean link;
            try {
                String tag=ReleaseCheck.latest();
                int difference=ReleaseCheck.compare(tag,installedVersion);
                message=difference>0?"发现新版本 "+tag.replaceFirst("^v",""):"当前已是最新正式版";
                link=difference>0;
            } catch(IOException | SecurityException unavailable) {
                message="暂时无法连接，可重试或打开发行页"; link=true;
            }
            String result=message; boolean showLink=link;
            runOnUiThread(()->finishReleaseCheck(attempt,result,showLink));
        });
    }
    private void finishReleaseCheck(int attempt,String result,boolean showLink) {
        if(attempt!=releaseAttempt || !checkingRelease) return;
        checkingRelease=false;
        main.removeCallbacks(releaseTimeout);
        if(!isDestroyed() && web!=null) web.evaluateJavascript(
            "window.updateResult("+JSONObject.quote(result)+","+showLink+")",null);
    }
    public final class Bridge {
        @JavascriptInterface public String version(){return installedVersion;}
        @JavascriptInterface public void checkUpdate(){runOnUiThread(()->checkRelease());}
        @JavascriptInterface public void openRelease(){runOnUiThread(()->{
            try { startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(ReleaseCheck.PAGE))); }
            catch(ActivityNotFoundException e){say("未找到可打开发行页的浏览器");}
        });}
        @JavascriptInterface public String settings() { try{return Meter.settings();}catch(Exception e){return "{}";} }
        @JavascriptInterface public String live() {
            try {return Meter.live().put("player",playingFile).put("playing",playing)
                .put("pos",position).put("duration",duration).toString();}
            catch(Exception e){return "{}";}
        }
        @JavascriptInterface public String clips(){try{return Meter.clips().toString();}catch(Exception e){return "[]";}}
        @JavascriptInterface public String renameClip(String file,String label){return Meter.renameClip(file,label);}
        @JavascriptInterface public String waveform(String file){try{return Meter.wave(file);}catch(Exception e){return "[]";}}
        @JavascriptInterface public void start(){runOnUiThread(()->begin());}
        @JavascriptInterface public void stop(){runOnUiThread(()->{
            if("running".equals(Meter.mode)||"starting".equals(Meter.mode))
                startService(new Intent(MainActivity.this,MonitorService.class).setAction(MonitorService.STOP));
        });}
        @JavascriptInterface public void save(String key,String value) {
            SharedPreferences.Editor p=Meter.prefs.edit();
            try {
                switch(key) {
                    case "auto": case "lock": case "ai": p.putBoolean(key,"true".equals(value)); break;
                    case "threshold": p.putInt(key,Math.max(20,Math.min(115,Integer.parseInt(value)))); break;
                    case "minDuration": p.putInt(key,AudioEngine.clampMinDuration(Integer.parseInt(value))); break;
                    case "release": p.putInt(key,AudioEngine.clampRelease(Integer.parseInt(value))); break;
                    case "correction": p.putInt(key,Math.max(-300,Math.min(300,(int)Math.round(Double.parseDouble(value)*10)))); break;
                    default:return;
                }
                p.apply();
            }catch(NumberFormatException ignored){}
        }
        @JavascriptInterface public void play(String name){runOnUiThread(()->playFile(name));}
        @JavascriptInterface public void seek(String name,int ms){runOnUiThread(()->{
            if(!name.equals(playingFile)) playFile(name);
            if(player!=null && name.equals(playingFile)) {
                position=Math.max(0,Math.min(duration,ms)); player.seekTo(position);
            }
        });}
        @JavascriptInterface public void exportAudio(String name){runOnUiThread(()->exportClips(new String[]{name}));}
        @JavascriptInterface public void exportSelection(String json) {
            try {
                JSONArray selected=new JSONArray(json);
                if(selected.length()<2) return;
                String[] names=new String[selected.length()];
                for(int i=0;i<names.length;i++) names[i]=selected.getString(i);
                runOnUiThread(()->exportClips(names));
            } catch(JSONException e) {runOnUiThread(()->say("请选择需要导出的录音"));}
        }
        @JavascriptInterface public void removeAll(){runOnUiThread(()->confirmDelete(Meter.savedClips(),true));}
        @JavascriptInterface public void remove(String name){runOnUiThread(()->{
            File file=Meter.clip(name);
            if(file!=null) confirmDelete(new File[]{file},false);
        });}
        @JavascriptInterface public void tip(String message){runOnUiThread(()->say(message));}
    }
    @Override public void onBackPressed(){
        if(web==null){super.onBackPressed();return;}
        web.evaluateJavascript("window.goBack ? goBack() : false",s->{if(!"true".equals(s)) super.onBackPressed();});
    }
    @Override protected void onStop(){releasePlayer();super.onStop();}
    @Override protected void onDestroy(){main.removeCallbacks(releaseTimeout);releaseWorker.shutdownNow();releasePlayer();if(web!=null){web.removeJavascriptInterface("MeterApp");web.destroy();}super.onDestroy();}
}
