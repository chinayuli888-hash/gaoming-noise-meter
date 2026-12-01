package cn.gaoming.noisemeter;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.util.Arrays;
import java.util.Locale;

final class Meter {
    static volatile String mode="idle", error="", source="等待监测", scene="等待监测";
    static volatile boolean playback=false;
    static volatile AudioEngine audio;
    static SharedPreferences prefs;
    private static SharedPreferences clipLabels;
    static synchronized void init(Context context) {
        if(audio!=null) return;
        prefs=context.getSharedPreferences("options",Context.MODE_PRIVATE);
        clipLabels=context.getSharedPreferences("clip_labels",Context.MODE_PRIVATE);
        File dir=new File(context.getFilesDir(),"clips");
        if(!dir.isDirectory()) dir.mkdirs();
        AudioEngine engine=new AudioEngine(dir); engine.recover(); audio=engine;
    }
    static String settings() throws Exception {
        return new JSONObject().put("auto",prefs.getBoolean("auto",true))
          .put("lock",prefs.getBoolean("lock",true)).put("ai",prefs.getBoolean("ai",true))
          .put("threshold",prefs.getInt("threshold",65))
          .put("minDuration",minDuration()).put("release",release())
          .put("correction",prefs.getInt("correction",0)/10.0).toString();
    }
    static int minDuration() {
        return AudioEngine.clampMinDuration(prefs.getInt("minDuration",AudioEngine.DEFAULT_SECONDS));
    }
    static int release() {
        return AudioEngine.clampRelease(prefs.getInt("release",AudioEngine.DEFAULT_SECONDS));
    }
    static File clip(String id) {
        if(id==null || !id.matches("[0-9]{1,18}_-?[0-9]{1,5}_[0-9]{1,2}[.]wav")) return null;
        File f=new File(audio.directory,id); return f.isFile()?f:null;
    }
    static File[] savedClips() {
        File[] files=audio.directory.listFiles((d,n)->clip(n)!=null);
        return files==null?new File[0]:files;
    }
    static synchronized String renameClip(String file,String label) {
        if(clip(file)==null) return "片段已不存在";
        if(label==null) return "请输入声音名称";
        SharedPreferences.Editor edit=clipLabels.edit();
        if(label.isEmpty()) edit.remove(file);
        else edit.putString(file,label);
        edit.apply();
        synchronized(audio) { audio.revision++; }
        return "";
    }
    static synchronized boolean deleteClip(File file) {
        if(!file.delete() && file.exists()) return false;
        if(clipLabels.contains(file.getName())) clipLabels.edit().remove(file.getName()).apply();
        return true;
    }
    static JSONArray clips() throws Exception {
        File[] files=savedClips();
        JSONArray list=new JSONArray();
        Arrays.sort(files,(a,b)->b.getName().compareTo(a.getName()));
        for(File file:files) {
            String[] parts=file.getName().replace(".wav","").split("_");
            int id=Integer.parseInt(parts[2]);
            String detected=id>0 && id<SourceDetector.NAMES.length?"疑似"+SourceDetector.NAMES[id]:"暂无法判断";
            list.put(new JSONObject().put("file",file.getName()).put("time",Long.parseLong(parts[0]))
                .put("peak",Integer.parseInt(parts[1])/10.0)
                .put("label",clipLabels.getString(file.getName(),detected))
                .put("ms",Math.max(0,(file.length()-44)*1000/(AudioEngine.RATE*2))));
        }
        return list;
    }
    static String wave(String id) throws IOException {
        File file=clip(id); if(file==null) return "[]";
        JSONArray result=new JSONArray(); byte[] buf=new byte[512];
        try(RandomAccessFile in=new RandomAccessFile(file,"r")) {
            long data=Math.max(0,in.length()-44);
            for(int i=0;i<72;i++) {
                long pos=44+((data/2*i)/72)*2;
                in.seek(pos); int n=in.read(buf); int max=0;
                for(int k=0;k+1<n;k+=2) max=Math.max(max,Math.abs((short)((buf[k]&255)|(buf[k+1]<<8))));
                result.put(max);
            }
        }
        return result.toString();
    }
    static JSONObject live() throws Exception {
        AudioEngine a=audio; JSONObject o=new JSONObject();
        synchronized(a) {
            o.put("mode",mode).put("err",error).put("source",source).put("scene",scene)
              .put("has",a.count>0).put("db",a.current).put("avg",a.average).put("max",a.highest)
              .put("event",a.activeId).put("rev",a.revision);
            JSONArray history=new JSONArray();
            int start=(a.index-a.count+AudioEngine.HISTORY)%AudioEngine.HISTORY;
            // Keep per-half-second maxima, so brief knocks stay visible and selectable.
            for(int i=0;i<a.count;) {
                int best=(start+i)%AudioEngine.HISTORY; long id=a.events[best];
                long bucket=a.times[best]/500;
                do {
                    int k=(start+i)%AudioEngine.HISTORY;
                    if(a.levels[k]>a.levels[best]) best=k;
                    if(a.events[k]!=0) id=a.events[k]; i++;
                } while(i<a.count && a.times[(start+i)%AudioEngine.HISTORY]/500==bucket);
                history.put(new JSONArray().put(a.times[best]).put(Math.round(a.levels[best]*10)/10.0).put(id));
            }
            o.put("history",history);
        }
        return o;
    }
}
