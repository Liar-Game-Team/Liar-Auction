package liarauction.client.ui;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/**
 * 효과음 (#98). 소리는 음원 파일 없이 여기서 계산해 만든다 (저작권 걱정이 없고 jar에서도 그대로 남).
 * 재생은 별도 스레드에서 하고, 소리 장치가 없거나 재생에 실패하면 조용히 끈다: 게임은 계속된다.
 */
class Sounds {

    enum Effect {
        /** 낙찰 망치: 탕, 탕 */
        GAVEL,
        /** 입찰: 짧은 종소리 */
        BID,
        /** 작품을 덮은 천이 걷히는 소리 */
        CURTAIN,
        /** 마감 5초 전부터 1초마다 */
        TICK
    }

    static final float RATE = 44_100f;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
    /** 동시에 겹칠 수 있는 소리 수. 넘치면 그 소리는 건너뛴다 */
    private static final int VOICES = 4;

    private final Map<Effect, byte[]> samples = new EnumMap<>(Effect.class);
    private final ExecutorService players;
    private volatile boolean muted;
    /** 소리 장치가 없어서 포기했으면 true */
    private volatile boolean unavailable;

    Sounds() {
        players = new ThreadPoolExecutor(0, VOICES, 10, TimeUnit.SECONDS, new SynchronousQueue<>(),
                task -> {
                    Thread t = new Thread(task, "sound");
                    t.setDaemon(true);
                    return t;
                }, new ThreadPoolExecutor.DiscardPolicy());
    }

    /** 소리를 내지 않는 것 (테스트, 미리보기) */
    static Sounds silent() {
        return new Sounds() {
            @Override
            void play(Effect effect) {
            }
        };
    }

    boolean isMuted() {
        return muted;
    }

    /** 소리 장치가 없어서 껐는지 (테스트용) */
    boolean isUnavailable() {
        return unavailable;
    }

    void setMuted(boolean muted) {
        this.muted = muted;
        muteListeners.forEach(l -> l.accept(muted));
    }

    private final java.util.List<java.util.function.Consumer<Boolean>> muteListeners =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /** 소리 켜짐·꺼짐이 바뀌면 (버튼 모양 맞추기) */
    void addMuteListener(java.util.function.Consumer<Boolean> listener) {
        muteListeners.add(listener);
    }

    /** 바로 돌아온다 (화면이 멈추지 않게) */
    void play(Effect effect) {
        if (!muted && !unavailable) {
            players.execute(() -> playNow(effect));
        }
    }

    private void playNow(Effect effect) {
        byte[] pcm;
        synchronized (samples) {
            pcm = samples.computeIfAbsent(effect, Sounds::synthesize);
        }
        try (SourceDataLine line = openLine()) {
            line.open(FORMAT);
            line.start();
            line.write(pcm, 0, pcm.length);
            line.drain();
        } catch (LineUnavailableException e) {
            // 다른 프로그램이 장치를 쓰는 중: 이번 소리만 건너뛴다
        } catch (RuntimeException e) {
            // 소리 장치가 없음: 소리만 포기한다
            unavailable = true;
            System.err.println("[클라이언트] 소리를 낼 수 없어 끕니다: " + e.getMessage());
        }
    }

    /** 소리 장치 (테스트에서 바꿔 끼움) */
    SourceDataLine openLine() throws LineUnavailableException {
        return AudioSystem.getSourceDataLine(FORMAT);
    }

    /** 16비트 모노 PCM */
    static byte[] synthesize(Effect effect) {
        double[] wave = switch (effect) {
            case GAVEL -> gavel();
            case BID -> bell();
            case CURTAIN -> curtain();
            case TICK -> tick();
        };
        byte[] pcm = new byte[wave.length * 2];
        for (int i = 0; i < wave.length; i++) {
            int v = (int) (Math.max(-1, Math.min(1, wave[i])) * 32_000);
            pcm[2 * i] = (byte) v;
            pcm[2 * i + 1] = (byte) (v >> 8);
        }
        return pcm;
    }

    private static double[] silence(double seconds) {
        return new double[(int) (RATE * seconds)];
    }

    /** 나무를 두드리는 소리 두 번: 낮은 울림 + 아주 짧은 잡음 */
    private static double[] gavel() {
        double[] out = silence(0.75);
        Random noise = new Random(1);
        for (double start : new double[] {0, 0.24}) {
            for (int i = (int) (start * RATE); i < out.length; i++) {
                double t = i / RATE - start;
                double attack = Math.min(1, t / 0.001);
                out[i] += attack * (0.50 * Math.sin(2 * Math.PI * 190 * t) * Math.exp(-t * 26)
                        + 0.28 * Math.sin(2 * Math.PI * 430 * t) * Math.exp(-t * 42)
                        + 0.16 * Math.sin(2 * Math.PI * 1150 * t) * Math.exp(-t * 80)
                        + 0.30 * (noise.nextDouble() * 2 - 1) * Math.exp(-t * 300));
            }
        }
        return out;
    }

    /** 밝은 종소리 */
    private static double[] bell() {
        double[] out = silence(0.45);
        for (int i = 0; i < out.length; i++) {
            double t = i / RATE;
            double attack = Math.min(1, t / 0.003);
            out[i] = fadeOut(t, 0.45) * attack * (0.26 * Math.sin(2 * Math.PI * 1046.5 * t) * Math.exp(-t * 9)
                    + 0.14 * Math.sin(2 * Math.PI * 1568 * t) * Math.exp(-t * 12)
                    + 0.07 * Math.sin(2 * Math.PI * 2637 * t) * Math.exp(-t * 20));
        }
        return out;
    }

    /** 천이 스치는 소리: 낮은 소리만 남긴 잡음이 커졌다 작아짐 */
    private static double[] curtain() {
        // 커튼이 열리는 시간과 같게 (FullScreenReveal)
        double length = 2.0;
        double[] out = silence(length);
        Random noise = new Random(2);
        double low = 0;
        double lower = 0;
        for (int i = 0; i < out.length; i++) {
            double t = i / RATE;
            double cutoff = 0.05 + 0.10 * Math.sin(Math.PI * t / length);
            low += cutoff * (noise.nextDouble() * 2 - 1 - low);
            lower += 0.012 * (low - lower);
            double swell = Math.pow(Math.sin(Math.PI * t / length), 1.5);
            out[i] = 0.7 * swell * (low - lower);
        }
        return out;
    }

    /** 시계 초침처럼 짧게 */
    private static double[] tick() {
        double[] out = silence(0.09);
        for (int i = 0; i < out.length; i++) {
            double t = i / RATE;
            out[i] = fadeOut(t, 0.09) * Math.min(1, t / 0.001) * 0.36
                    * Math.sin(2 * Math.PI * 880 * t) * Math.exp(-t * 55);
        }
        return out;
    }

    /** 끝에서 "틱" 하고 끊기지 않게 마지막 20ms를 줄인다 */
    private static double fadeOut(double t, double length) {
        return Math.max(0, Math.min(1, (length - t) / 0.02));
    }
}
