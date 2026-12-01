package cn.gaoming.noisemeter;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A 100 ms mono PCM frame drives both the meter and the event gate. */
final class AudioEngine {
    static final int RATE = 16000, FRAME = 1600, HISTORY = 600;
    static final int DEFAULT_SECONDS = 5;
    private static final int MAX_RELEASE_SECONDS = 30;
    private static final int FRAMES_PER_SECOND = RATE / FRAME;
    private static final int FRAME_BYTES = FRAME * 2;
    // A quiet tail can still arrive after the last loud frame before rollover.
    private static final long ROLLOVER_FRAMES =
        (0xffffffffL - 36) / FRAME_BYTES - MAX_RELEASE_SECONDS * FRAMES_PER_SECOND;
    private static final Pattern PARTIAL_NAME =
        Pattern.compile("([0-9]+)(?:[.]part|(?:[.]min([0-9]{1,2}))?([.]lead)?[.]rec)");
    final File directory;
    final double[] levels = new double[HISTORY];
    final long[] times = new long[HISTORY], events = new long[HISTORY];
    int index, count, revision;
    double current, average, highest;
    private double sumEnergy;
    private long samples, lastId;
    private final byte[] bytes = new byte[FRAME * 2], lead = new byte[FRAME * 2];
    private boolean hasLead;
    private RandomAccessFile out;
    private File partial;
    long activeId;
    private int quietFrames, writtenFrames;
    private int minFrames, releaseFrames;
    private boolean includedLead;
    private double eventPeak;
    private final double[] votes = new double[32];

    AudioEngine(File directory) { this.directory = directory; }

    static int clampMinDuration(int seconds) { return Math.max(5, Math.min(60, seconds)); }
    static int clampRelease(int seconds) { return Math.max(5, Math.min(MAX_RELEASE_SECONDS, seconds)); }

    static double energy(short[] frame) {
        double sum = 0, square = 0;
        for (short sample : frame) { sum += sample; square += (double) sample * sample; }
        double mean = sum / frame.length;
        return Math.max(0, square / frame.length - mean * mean) / (32768.0 * 32768.0);
    }
    static double db(double energy, double correction) {
        return Math.max(0, 94 + correction + 10 * Math.log10(Math.max(1e-12, energy)));
    }
    synchronized void reset() throws IOException {
        finish(); index = count = 0; current = average = highest = sumEnergy = 0;
        samples = 0; hasLead = false;
    }
    synchronized void process(short[] frame, long time, boolean auto, int threshold,
                              int minDuration, int release,
                              double correction, int label, float confidence) throws IOException {
        double power = energy(frame);
        current = db(power, correction);
        sumEnergy += power * Math.pow(10, correction / 10.0) * frame.length;
        samples += frame.length;
        average = db(sumEnergy / samples, 0);
        highest = Math.max(highest, current);
        boolean loud = current >= threshold;
        if (!auto && out != null) finish();
        if (auto) {
            for (int i=0; i<frame.length; i++) {
                bytes[2*i]=(byte)frame[i]; bytes[2*i+1]=(byte)(frame[i]>>8);
            }
            if (loud && out != null && writtenFrames >= ROLLOVER_FRAMES) {
                finish();
                hasLead = false; // The preceding file already contains the previous frame.
            }
            if (out == null && loud) begin(time, minDuration, release);
        }
        long event = 0;
        if (out != null) {
            out.write(bytes); writtenFrames++;
            if (loud) { quietFrames = 0; event = activeId; } else quietFrames++;
            eventPeak = Math.max(eventPeak, current);
            if (label > 0 && label < votes.length && confidence > 0 && quietFrames <= 7) votes[label] += confidence;
            if (quietFrames >= releaseFrames && meetsMinimum()) finish();
        }
        levels[index] = current; times[index] = time; events[index] = event;
        index = (index + 1) % HISTORY; count = Math.min(count + 1, HISTORY);
        if (auto) System.arraycopy(bytes, 0, lead, 0, bytes.length);
        hasLead = auto;
    }
    private void begin(long time, int minDuration, int release) throws IOException {
        if (directory.getUsableSpace() < 2L*1024*1024) throw new IOException("录音存储空间不足");
        int minSeconds = clampMinDuration(minDuration);
        minFrames = minSeconds * FRAMES_PER_SECOND;
        releaseFrames = clampRelease(release) * FRAMES_PER_SECOND;
        // The partial file carries the clip's minimum across a process restart.
        String suffix = ".min" + minSeconds + (hasLead ? ".lead.rec" : ".rec");
        long id = Math.max(time - (hasLead ? 200 : 100), lastId + 1);
        do {
            partial = new File(directory, id + suffix);
            if (partial.createNewFile()) break;
            id++;
        } while (true);
        activeId = lastId = id; out = new RandomAccessFile(partial, "rw");
        out.write(header(0)); writtenFrames = 0; quietFrames = 0; eventPeak = 0;
        Arrays.fill(votes, 0);
        includedLead = hasLead;
        if (includedLead) { out.write(lead); writtenFrames++; }
    }
    private boolean meetsMinimum() {
        return writtenFrames - (includedLead ? 1 : 0) >= minFrames;
    }
    synchronized void pause() throws IOException { finish(); hasLead=false; }
    synchronized void finish() throws IOException {
        if (out == null) return;
        RandomAccessFile file = out; out = null;
        long id=activeId; activeId=0;
        int chosen=0;
        for (int i=1;i<votes.length;i++) if (votes[i]>votes[chosen]) chosen=i;
        if (!meetsMinimum()) {
            file.close();
            if (!partial.delete()) throw new IOException("无法清理未达到最短时长的录音");
            return;
        }
        long payload=(long)writtenFrames * FRAME_BYTES;
        try {
            file.setLength(44 + payload);
            file.seek(0);
            file.write(header(payload));
            file.getFD().sync();
        } finally { file.close(); }
        File target=new File(directory,id+"_"+Math.round(eventPeak*10)+"_"+chosen+".wav");
        if (!partial.renameTo(target)) throw new IOException("无法保存录音");
        revision++;
    }
    static byte[] header(long bytes) {
        ByteBuffer b=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt((int)bytes+36).putInt(0x45564157).putInt(0x20746d66)
          .putInt(16).putShort((short)1).putShort((short)1).putInt(RATE).putInt(RATE*2)
          .putShort((short)2).putShort((short)16).putInt(0x61746164).putInt((int)bytes);
        return b.array();
    }
    // Interrupted writes are sealed exactly once before any recording thread starts.
    void recover() {
        File[] files=directory.listFiles();
        if (files==null) return;
        for (File f:files) {
            String name=f.getName();
            Matcher partialName=PARTIAL_NAME.matcher(name);
            if (!partialName.matches()) continue;
            try {
                long data=(f.length()-44)/2*2;
                if (name.endsWith(".rec")) {
                    data=data / FRAME_BYTES * FRAME_BYTES;
                    String savedMin=partialName.group(2);
                    int seconds=savedMin==null ? DEFAULT_SECONDS : clampMinDuration(Integer.parseInt(savedMin));
                    int leadFrames=partialName.group(3)==null ? 0 : 1;
                    long minBytes=(long)(seconds * FRAMES_PER_SECOND + leadFrames) * FRAME_BYTES;
                    if (data < minBytes) { f.delete(); continue; }
                }
                if (data<=0) { f.delete(); continue; }
                try (RandomAccessFile a=new RandomAccessFile(f,"rw")) {
                    a.setLength(44+data); a.seek(0); a.write(header(data)); a.getFD().sync();
                }
                f.renameTo(new File(directory,partialName.group(1)+"_-1_0.wav"));
            } catch(IOException ignored) { /* retry on next launch */ }
        }
    }
}
