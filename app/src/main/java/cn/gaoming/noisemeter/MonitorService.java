package cn.gaoming.noisemeter;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.os.*;

public final class MonitorService extends Service {
    static final String STOP="cn.gaoming.noisemeter.STOP";
    private static final int NOTICE=17;
    private volatile boolean end;
    private Thread worker;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final BroadcastReceiver screen=new BroadcastReceiver() {
        @Override public void onReceive(Context c,Intent intent) {
            if(!Meter.prefs.getBoolean("lock",true)) requestEnd();
        }
    };
    @Override public void onCreate() {
        super.onCreate(); Meter.init(this);
        IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        if(Build.VERSION.SDK_INT>=33) registerReceiver(screen,filter,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(screen,filter);
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel("meter","噪声监测",NotificationManager.IMPORTANCE_LOW));
    }
    private Notification notification(String text) {
        int flags=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),flags);
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,MonitorService.class).setAction(STOP),flags);
        return new Notification.Builder(this,"meter").setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(getString(R.string.app_name)).setContentText(text)
            .setOnlyAlertOnce(true).setOngoing(true).setContentIntent(open)
            .addAction(new Notification.Action.Builder(null,"结束监测",stop).build()).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        if(intent!=null && STOP.equals(intent.getAction())) {
            requestEnd(); if(worker==null) stopSelf(); return START_NOT_STICKY;
        }
        if(worker!=null) return START_NOT_STICKY;
        try {
            Notification note=notification("正在启动麦克风");
            if(Build.VERSION.SDK_INT>=30) startForeground(NOTICE,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            else startForeground(NOTICE,note);
        } catch(RuntimeException e) {
            Meter.error="无法启动麦克风服务，请回到测量页并检查权限。";
            Meter.mode="idle"; stopSelf(); return START_NOT_STICKY;
        }
        end=false; Meter.mode="starting"; Meter.error="";
        worker=new Thread(this::capture,"GaomingAudio"); worker.start();
        return START_NOT_STICKY;
    }
    private void requestEnd() { end=true; if(worker!=null) Meter.mode="stopping"; }
    private AudioRecord microphone() {
        AudioManager manager=getSystemService(AudioManager.class);
        int[] inputs={"true".equals(manager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED))?
            MediaRecorder.AudioSource.UNPROCESSED:MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC};
        int capacity=Math.max(AudioRecord.getMinBufferSize(AudioEngine.RATE,
            AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT),AudioEngine.FRAME*2*12);
        for(int type:inputs) {
            AudioRecord rec=null;
            try {
                rec=new AudioRecord(type,AudioEngine.RATE,AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,capacity);
                if(rec.getState()==AudioRecord.STATE_INITIALIZED) {
                    rec.startRecording();
                    if(rec.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING) return rec;
                }
            } catch(IllegalArgumentException|IllegalStateException ignored) { }
            if(rec!=null) rec.release();
        }
        throw new IllegalStateException("无法取得麦克风");
    }
    private void capture() {
        AudioRecord rec=null; SourceDetector detector=null;
        PowerManager.WakeLock wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Gaoming:NoiseCapture");
        try {
            wake.acquire(); Meter.audio.reset(); Meter.source=Meter.scene="正在分析";
            try { detector=new SourceDetector(this); }
            catch(Exception|LinkageError ignored) { Meter.source=Meter.scene="识别暂不可用"; }
            rec=microphone(); Meter.mode="running";
            getSystemService(NotificationManager.class).notify(NOTICE,notification("正在监测 · 点此返回"));
            short[] frame=new short[AudioEngine.FRAME];
            boolean paused=false, previousAi=false;
            long discardThrough=0;
            while(!end) {
                int got=0;
                while(!end && got<frame.length) {
                    int n=rec.read(frame,got,frame.length-got,AudioRecord.READ_BLOCKING);
                    if(n<=0) throw new IllegalStateException("音频输入已中断");
                    got+=n;
                }
                if(end) break;
                if(Meter.playback) {
                    if(!paused) { Meter.audio.pause(); if(detector!=null) detector.clear(); }
                    paused=true; discardThrough=SystemClock.elapsedRealtime()+300; continue;
                }
                if(paused && SystemClock.elapsedRealtime()<discardThrough) continue;
                paused=false;
                boolean ai=Meter.prefs.getBoolean("ai",true);
                if(ai && detector!=null) {
                    if(!previousAi) detector.clear();
                    try {
                        detector.accept(frame);
                        Meter.source=detector.label==0?"暂无法判断":SourceDetector.NAMES[detector.label];
                        Meter.scene=detector.scene;
                    } catch(RuntimeException|LinkageError err) {
                        detector.close(); detector=null; Meter.source=Meter.scene="识别暂不可用";
                    }
                } else Meter.source=Meter.scene=ai?"识别暂不可用":"已关闭";
                previousAi=ai;
                Meter.audio.process(frame,System.currentTimeMillis(),Meter.prefs.getBoolean("auto",true),
                    Meter.prefs.getInt("threshold",65),Meter.minDuration(),Meter.release(),
                    Meter.prefs.getInt("correction",0)/10.0,ai && detector!=null?detector.label:0,
                    ai && detector!=null?detector.confidence:0);
            }
        } catch(Exception failure) {
            Meter.error=failure instanceof java.io.IOException?"录音存储失败，请检查剩余空间。":
                "麦克风不可用或已中断。请检查录音权限和系统麦克风开关，再开始监测。";
        } finally {
            if(rec!=null) { try { rec.stop(); } catch(RuntimeException ignored) {} rec.release(); }
            try { Meter.audio.pause(); } catch(Exception e) { Meter.error="片段保存失败，请检查存储空间。"; }
            if(detector!=null) detector.close();
            if(wake.isHeld()) wake.release();
            ui.post(()->{stopForeground(STOP_FOREGROUND_REMOVE); worker=null; Meter.mode="idle"; stopSelf();});
        }
    }
    @Override public void onDestroy() {
        end=true; unregisterReceiver(screen); if(worker==null) Meter.mode="idle"; super.onDestroy();
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
