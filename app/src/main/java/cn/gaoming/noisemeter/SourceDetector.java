package cn.gaoming.noisemeter;

import android.content.res.AssetFileDescriptor;
import android.content.Context;
import org.tensorflow.lite.Interpreter;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.util.Arrays;

/** YAMNet's 0.975 s window is evaluated every 0.5 s, entirely on device. */
final class SourceDetector implements AutoCloseable {
    static final String[] NAMES={"暂无法判断","人声","敲击声","电钻声","施工工具声","风机或空调声","道路车流声","发动机声","键盘声","音乐","鸟鸣","风雨声","警报声","机械运转声","轨道交通声","室内家电声"};
    final Interpreter network;
    final float[] input=new float[15600];
    final float[][] output=new float[1][521];
    int filled, untilNext, label;
    float confidence;
    String scene="暂无法判断";
    SourceDetector(Context context) throws IOException {
        try (AssetFileDescriptor fd=context.getAssets().openFd("yamnet.tflite");
             FileInputStream in=new FileInputStream(fd.getFileDescriptor())) {
            network=new Interpreter(in.getChannel().map(FileChannel.MapMode.READ_ONLY,
                    fd.getStartOffset(),fd.getDeclaredLength()),new Interpreter.Options().setNumThreads(2));
        }
    }
    void clear() {
        filled=untilNext=label=0; confidence=0; scene="暂无法判断"; Arrays.fill(input,0);
    }
    void accept(short[] frame) {
        int n=frame.length;
        System.arraycopy(input,n,input,0,input.length-n);
        for (int i=0;i<n;i++) input[input.length-n+i]=frame[i]/32768f;
        filled=Math.min(input.length,filled+n);
        if (filled<input.length || --untilNext>0) return;
        untilNext=5;
        network.run(input,output); decode(output[0]);
    }
    private static int group(int i) {
        if (i<=23 || i==65) return 1;
        if (i==353 || i==354 || i==413 || i==352) return 2;
        if (i==419) return 3;
        if (i>=412 && i<=418) return 4;
        if (i==406 || i==407) return 5;
        if (i>=300 && i<=321) return 6;
        if (i>=337 && i<=347) return 7;
        if (i==378 || i==380) return 8;
        if (i>=132 && i<=276) return 9;
        if (i>=106 && i<=115) return 10;
        if (i>=277 && i<=284) return 11;
        if (i==382 || i>=390 && i<=394) return 12;
        if (i==398 || i>=403 && i<=405) return 13;
        if (i>=322 && i<=328) return 14;
        if (i==363 || i==367 || i==371) return 15;
        return 0;
    }
    private void decode(float[] scores) {
        float[] grouped=new float[NAMES.length]; float overall=0;
        for (int i=0;i<scores.length;i++) {
            overall=Math.max(overall,scores[i]); int g=group(i);
            if (g>0) grouped[g]=Math.max(grouped[g],scores[i]);
        }
        int winner=1;
        for(int i=2;i<grouped.length;i++) if(grouped[i]>grouped[winner]) winner=i;
        float runner=0;
        for(int i=1;i<grouped.length;i++) if(i!=winner) runner=Math.max(runner,grouped[i]);
        confidence=grouped[winner];
        label=(confidence>=0.18f && confidence>=overall*0.48f && confidence>=runner*1.12f)?winner:0;
        if(label==0) confidence=0;
        String[] amb={"室内小空间","室内大厅","室内公共空间","室外城市环境","室外自然环境"};
        int best=500;
        for(int i=501;i<=504;i++) if(scores[i]>scores[best]) best=i;
        if(scores[best]>=0.26f) scene=amb[best-500];
        else if(label==6) scene="临街或道路附近";
        else if(label==3 || label==4) scene="可能有施工作业";
        else if(label==5) scene="可能有通风设备";
        else if(label==8) scene="可能有办公活动";
        else scene="暂无法判断";
    }
    public void close() { network.close(); }
}
