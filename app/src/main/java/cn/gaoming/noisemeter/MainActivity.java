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
import org.json.*;
import java.io.*;

public final class MainActivity extends Activity {
    private WebView web;
    private MediaPlayer player;
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile String playingFile="";
    private volatile boolean playing;
    private volatile int position,duration;
    private String exportFile="";
    private final Runnable progress=new Runnable(){
        public void run() {
            if(player==null || !playing) return;
            try { position=player.getCurrentPosition(); } catch(IllegalStateException ignored) {return;}
            main.postDelayed(this,180);
        }
    };
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved); Meter.init(this);
        if(saved!=null) exportFile=saved.getString("export","");
        try { web=new WebView(this); }
        catch(RuntimeException unavailable) {
            new AlertDialog.Builder(this).setTitle("需要 Android 系统 WebView")
                .setMessage("请在系统应用设置中启用或更新 Android System WebView，然后重新打开噪声测量仪。")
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
        web.addJavascriptInterface(new Bridge(),"MeterApp"); setContentView(web);
        if(Build.VERSION.SDK_INT>=35 && getApplicationInfo().targetSdkVersion>=35) {
            web.setOnApplyWindowInsetsListener((view,insets)->{
                android.graphics.Insets e=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                view.setPadding(e.left,e.top,e.right,e.bottom); return WindowInsets.CONSUMED;
            });
        }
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
    private void exportClip(String name) {
        if(Meter.clip(name)==null) return;
        exportFile=name;
        String time=new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",java.util.Locale.ROOT)
            .format(new java.util.Date(Long.parseLong(name.split("_")[0])));
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("audio/wav").putExtra(Intent.EXTRA_TITLE,"高明声测-"+time+".wav");
        try { startActivityForResult(intent,20); } catch(ActivityNotFoundException e) { say("未找到系统文件选择器"); }
    }
    @Override protected void onSaveInstanceState(Bundle out) {out.putString("export",exportFile);super.onSaveInstanceState(out);}
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=20) return;
        File file=Meter.clip(exportFile); exportFile="";
        if(result!=RESULT_OK || data==null || data.getData()==null) return;
        Uri destination=data.getData();
        new Thread(()->{
            try(InputStream in=new FileInputStream(file); OutputStream out=getContentResolver().openOutputStream(destination,"wt")) {
                if(out==null) throw new IOException();
                byte[] b=new byte[16384]; int n;
                while((n=in.read(b))!=-1) out.write(b,0,n);
            } catch(Exception e) {runOnUiThread(()->say("导出失败，请检查目标位置"));return;}
            runOnUiThread(()->say("WAV 录音已导出"));
        },"GaomingExport").start();
    }
    public final class Bridge {
        @JavascriptInterface public String settings() { try{return Meter.settings();}catch(Exception e){return "{}";} }
        @JavascriptInterface public String live() {
            try {return Meter.live().put("player",playingFile).put("playing",playing)
                .put("pos",position).put("duration",duration).toString();}
            catch(Exception e){return "{}";}
        }
        @JavascriptInterface public String clips(){try{return Meter.clips().toString();}catch(Exception e){return "[]";}}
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
                    case "release": int seconds=Integer.parseInt(value); if(seconds!=1 && seconds!=3 && seconds!=5 && seconds!=10)return; p.putInt(key,seconds); break;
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
        @JavascriptInterface public void exportAudio(String name){runOnUiThread(()->exportClip(name));}
        @JavascriptInterface public void remove(String name){runOnUiThread(()->{
            File f=Meter.clip(name); if(f==null) return;
            new AlertDialog.Builder(MainActivity.this).setTitle("删除这段录音？").setMessage("删除后无法恢复。")
                .setNegativeButton("保留",null).setPositiveButton("删除",(d,w)->{
                    if(name.equals(playingFile)) releasePlayer();
                    if(f.delete()) { synchronized(Meter.audio){Meter.audio.revision++;} }else say("删除失败");
                }).show();
        });}
        @JavascriptInterface public void tip(String message){runOnUiThread(()->say(message));}
    }
    @Override public void onBackPressed(){
        if(web==null){super.onBackPressed();return;}
        web.evaluateJavascript("window.goBack ? goBack() : false",s->{if(!"true".equals(s)) super.onBackPressed();});
    }
    @Override protected void onStop(){releasePlayer();super.onStop();}
    @Override protected void onDestroy(){releasePlayer();if(web!=null){web.removeJavascriptInterface("MeterApp");web.destroy();}super.onDestroy();}
}
