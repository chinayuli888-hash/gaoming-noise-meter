package cn.gaoming.noisemeter;

import java.io.*;
import java.util.*;

/** Writes one PCM stream in capture order. All app versions use the same 44-byte WAV header. */
final class ClipExport {
    static long timestamp(File file) {
        String name=file.getName();
        return Long.parseLong(name.substring(0,name.indexOf('_')));
    }
    static File[] resolve(String[] names) throws IOException {
        if(names.length==0) throw new IOException("未选择录音");
        File[] files=new File[names.length];
        Set<String> unique=new HashSet<>();
        for(int i=0;i<names.length;i++) {
            files[i]=Meter.clip(names[i]);
            if(files[i]==null || !unique.add(names[i])) throw new IOException("所选录音已变化，请重新选择");
        }
        Arrays.sort(files,Comparator.comparingLong(ClipExport::timestamp).thenComparing(File::getName));
        return files;
    }
    static long payloadBytes(File[] files) throws IOException {
        long total=0;
        byte[] header=new byte[44];
        for(File f:files) {
            long length=f.length()-44;
            if(length<=0 || (length&1)!=0) throw new IOException("录音不完整");
            if(length>0xffffffffL-36-total) throw new IOException("所选录音超过 WAV 容量，请分批导出");
            try(DataInputStream in=new DataInputStream(new FileInputStream(f))) { in.readFully(header); }
            if(!Arrays.equals(header,AudioEngine.header(length))) throw new IOException("录音格式不兼容");
            total+=length;
        }
        return total;
    }
    static void write(File[] files,long total,OutputStream out) throws IOException {
        out.write(AudioEngine.header(total));
        byte[] buffer=new byte[65536];
        for(File f:files) {
            try(FileInputStream in=new FileInputStream(f)) {
                in.getChannel().position(44);
                int count;
                while((count=in.read(buffer))!=-1) out.write(buffer,0,count);
            }
        }
    }
}
