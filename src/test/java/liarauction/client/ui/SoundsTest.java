package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.sampled.SourceDataLine;
import org.junit.jupiter.api.Test;

class SoundsTest {

    @Test
    void everyEffectIsAudibleShortAndEndsQuietly() {
        for (Sounds.Effect effect : Sounds.Effect.values()) {
            byte[] pcm = Sounds.synthesize(effect);
            assertEquals(0, pcm.length % 2, effect + ": 16비트");
            double seconds = pcm.length / 2 / Sounds.RATE;
            assertTrue(seconds <= 2.0, effect + " 길이 " + seconds);
            int peak = 0;
            for (int i = 0; i < pcm.length; i += 2) {
                peak = Math.max(peak, Math.abs(sample(pcm, i)));
            }
            assertTrue(peak > 3_000 && peak < 32_000, effect + " 최대 크기 " + peak);
            assertTrue(Math.abs(sample(pcm, pcm.length - 2)) < 300, effect + ": 끝에서 끊기는 소리가 나지 않게");
        }
    }

    @Test
    void missingSoundDeviceOnlyTurnsSoundOff() throws Exception {
        AtomicInteger tries = new AtomicInteger();
        Sounds sounds = new Sounds() {
            @Override
            SourceDataLine openLine() {
                tries.incrementAndGet();
                throw new IllegalArgumentException("장치 없음");
            }
        };
        sounds.setMuted(true);
        sounds.play(Sounds.Effect.BID);
        assertFalse(sounds.isUnavailable(), "소리를 꺼 두면 장치를 열지 않는다");
        sounds.setMuted(false);
        sounds.play(Sounds.Effect.BID);
        long end = System.nanoTime() + 5_000_000_000L;
        while (!sounds.isUnavailable() && System.nanoTime() < end) {
            Thread.sleep(5);
        }
        assertTrue(sounds.isUnavailable());
        sounds.play(Sounds.Effect.GAVEL);
        Thread.sleep(50);
        assertEquals(1, tries.get(), "한 번 실패하면 다시 열지 않는다");
    }

    @Test
    void lobbyMusicIsAPlayableWavAndVolumeScales() throws Exception {
        for (String track : BackgroundMusic.TRACKS) {
            try (var raw = SoundsTest.class.getResourceAsStream(track)) {
                assertNotNull(raw, track);
                var in = javax.sound.sampled.AudioSystem.getAudioInputStream(new java.io.BufferedInputStream(raw));
                assertEquals(16, in.getFormat().getSampleSizeInBits(), track);
                assertFalse(in.getFormat().isBigEndian(), track);
                assertTrue(in.getFrameLength() / in.getFormat().getFrameRate() > 60, track + ": 1분 넘게");
            }
        }
        java.util.Random random = new java.util.Random(1);
        int last = -1;
        java.util.Set<Integer> played = new java.util.HashSet<>();
        for (int i = 0; i < 100; i++) {
            int next = BackgroundMusic.nextTrack(random, last);
            assertNotEquals(last, next, "같은 곡이 연달아 나오지 않는다");
            played.add(next);
            last = next;
        }
        assertEquals(BackgroundMusic.TRACKS.size(), played.size(), "모든 곡이 나온다");
        byte[] src = {(byte) 0xE8, 0x03, 0x18, (byte) 0xFC};
        byte[] out = new byte[4];
        BackgroundMusic.scale(src, 0, out, 4, 0.5f);
        assertEquals(500, sample(out, 0));
        assertEquals(-500, sample(out, 2));
    }

    private static int sample(byte[] pcm, int i) {
        return (short) ((pcm[i] & 0xFF) | pcm[i + 1] << 8);
    }
}
