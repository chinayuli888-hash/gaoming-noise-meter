package cn.gaoming.noisemeter;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.io.*;
import java.nio.file.Files;
import java.util.Arrays;
import static org.junit.Assert.*;

public class RecordingGateTest {
    @Rule public TemporaryFolder storage = new TemporaryFolder();
    private static final short[] QUIET = new short[AudioEngine.FRAME];
    private static final short[] LOUD = new short[AudioEngine.FRAME];
    static {
        for (int i=0; i<LOUD.length; i++) LOUD[i]=(short)(i%2==0 ? 16384 : -16384);
    }
    private long time=1700000000000L;
    private int minDuration=5, release=5;
    private void feed(AudioEngine engine,short[] samples,int frames) throws IOException {
        for (int i=0;i<frames;i++) engine.process(samples,time+=100,true,65,minDuration,release,0,0,0);
    }
    private File[] clips() {
        File[] files=storage.getRoot().listFiles((dir,name)->name.endsWith(".wav"));
        assertNotNull(files);
        Arrays.sort(files);
        return files;
    }
    private void assertFrames(File file,int frames) throws IOException {
        long data=(long)frames*AudioEngine.FRAME*2;
        assertEquals(data+44,file.length());
        try(DataInputStream in=new DataInputStream(new FileInputStream(file))) {
            byte[] header=new byte[44]; in.readFully(header);
            assertArrayEquals(AudioEngine.header(data),header);
        }
    }
    @Test public void quietAloneDoesNotCreateFilesAndBriefNoiseKeepsFiveSeconds() throws Exception {
        AudioEngine engine=new AudioEngine(storage.getRoot());
        feed(engine,QUIET,600); assertEquals(0,storage.getRoot().list().length);
        feed(engine,LOUD,1); assertTrue(engine.activeId!=0);
        feed(engine,QUIET,49); assertTrue(engine.activeId!=0); assertEquals(0,clips().length);
        feed(engine,QUIET,1); assertEquals(0,engine.activeId);
        assertEquals(1,clips().length);
        assertFrames(clips()[0],52); // Pre-roll, trigger, then five real seconds below threshold.
        feed(engine,QUIET,150);assertEquals(1,storage.getRoot().list().length);
    }
    @Test public void aSecondTriggerRestartsTheEntireQuietWindow() throws Exception {
        AudioEngine engine=new AudioEngine(storage.getRoot());
        feed(engine,LOUD,20); long first=engine.activeId;
        feed(engine,QUIET,49); feed(engine,LOUD,1); feed(engine,QUIET,49);
        assertEquals(first,engine.activeId);
        feed(engine,QUIET,1); assertFrames(clips()[0],120);
        feed(engine,LOUD,1); assertNotEquals(first,engine.activeId);
        feed(engine,QUIET,50); assertEquals(2,clips().length);
    }
    @Test public void longContinuousNoiseDoesNotSplitAtTenMinutes() throws Exception {
        AudioEngine engine=new AudioEngine(storage.getRoot());
        feed(engine,LOUD,1); long start=engine.activeId;
        feed(engine,LOUD,6199);
        assertEquals(start,engine.activeId); assertEquals(0,clips().length);
        feed(engine,QUIET,50); assertFrames(clips()[0],6250);
    }
    @Test public void explicitStopKeepsOnlyActualAudioOfAtLeastFiveSeconds() throws Exception {
        AudioEngine engine=new AudioEngine(storage.getRoot());
        feed(engine,QUIET,1);feed(engine,LOUD,49);engine.pause();
        assertEquals(0,storage.getRoot().list().length);
        feed(engine,LOUD,50);engine.pause();assertFrames(clips()[0],50);
        feed(engine,LOUD,1);engine.process(QUIET,time+=100,false,65,minDuration,release,0,0,0);
        assertEquals(1,storage.getRoot().list().length);
    }
    @Test public void interruptedRecordingsAndExistingFilesSurviveUpgradeCorrectly() throws Exception {
        File dir=storage.getRoot();
        File old=new File(dir,"100_500_0.wav");Files.write(old.toPath(),new byte[]{1,2,3});
        int frameBytes=AudioEngine.FRAME*2;
        for(String name:new String[]{"101.rec","102.lead.rec","103.lead.rec","104.part"}) {
            try(RandomAccessFile f=new RandomAccessFile(new File(dir,name),"rw")){
                int frames=name.startsWith("103")?51:name.startsWith("104")?3:50;
                f.setLength(44L+(long)frames*frameBytes);
            }
        }
        AudioEngine engine=new AudioEngine(dir);engine.recover();engine.recover();
        assertArrayEquals(new byte[]{1,2,3},Files.readAllBytes(old.toPath()));
        assertFrames(new File(dir,"101_-1_0.wav"),50);
        assertFalse(new File(dir,"102_-1_0.wav").exists());
        assertFrames(new File(dir,"103_-1_0.wav"),51);
        assertFrames(new File(dir,"104_-1_0.wav"),3);
        assertEquals(4,dir.list().length);
    }
    @Test public void thresholdEqualityIsAnImmediateTrigger() throws Exception {
        AudioEngine engine=new AudioEngine(storage.getRoot());
        short[] exact=new short[AudioEngine.FRAME]; // Zero energy maps to a clamped reading of 0 dB.
        engine.process(exact,time,true,0,minDuration,release,0,0,0);
        assertTrue(engine.activeId!=0);engine.pause();
    }
    @Test public void activeClipKeepsItsMinimumAndNextClipUsesNewQuietWindow() throws Exception {
        AudioEngine engine=new AudioEngine(storage.getRoot());
        minDuration=60;
        feed(engine,QUIET,1);
        feed(engine,LOUD,1);
        minDuration=5; release=30;
        feed(engine,QUIET,598);
        assertTrue(engine.activeId!=0); // 59.9 s from trigger, plus one pre-roll frame.
        feed(engine,QUIET,1);
        assertEquals(0,engine.activeId);
        assertFrames(clips()[0],601);

        feed(engine,LOUD,1);
        release=5;
        feed(engine,QUIET,299);
        assertTrue(engine.activeId!=0);
        feed(engine,LOUD,1);
        feed(engine,QUIET,299);
        assertTrue(engine.activeId!=0);
        feed(engine,QUIET,1);
        assertEquals(0,engine.activeId);
        assertFrames(clips()[1],602); // Pre-roll, trigger, 29.9 s, trigger, 30 s.
    }
    @Test public void pauseAndRecoveryUseTheMinimumRecordedWhenTheClipStarted() throws Exception {
        File dir=storage.getRoot(), recovery=storage.newFolder("recovery");
        AudioEngine engine=new AudioEngine(dir);
        minDuration=12;
        feed(engine,QUIET,1);
        feed(engine,LOUD,119);
        minDuration=5;
        long first=engine.activeId;
        File[] parts=dir.listFiles((d,n)->n.endsWith(".rec"));
        assertEquals(1,parts.length);
        Files.copy(parts[0].toPath(),new File(recovery,parts[0].getName()).toPath());
        engine.pause();
        assertEquals(0,clips().length);

        minDuration=12;
        feed(engine,LOUD,120);
        long second=engine.activeId;
        parts=dir.listFiles((d,n)->n.endsWith(".rec"));
        assertEquals(1,parts.length);
        Files.copy(parts[0].toPath(),new File(recovery,parts[0].getName()).toPath());
        engine.pause();
        assertFrames(clips()[0],120);

        new AudioEngine(recovery).recover();
        assertEquals(1,recovery.list().length);
        assertFalse(new File(recovery,first+"_-1_0.wav").exists());
        assertFrames(new File(recovery,second+"_-1_0.wav"),120);
    }
    @Test public void recordingSettingsClampAtTheSupportedBounds() {
        assertEquals(5,AudioEngine.clampMinDuration(-1));
        assertEquals(60,AudioEngine.clampMinDuration(61));
        assertEquals(17,AudioEngine.clampMinDuration(17));
        assertEquals(5,AudioEngine.clampRelease(4));
        assertEquals(30,AudioEngine.clampRelease(31));
        assertEquals(11,AudioEngine.clampRelease(11));
    }
}
