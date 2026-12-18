package liarauction.client.ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/**
 * 배경음악 (#114). 방 목록·대기실에서는 보통 크기로, 게임 중에는 작게 반복 재생한다.
 * {@link Sounds}의 소리 끄기를 같이 따른다. 음원이 없거나 소리 장치가 없으면 조용히 아무것도 하지 않는다.
 */
final class BackgroundMusic {

    static final String RESOURCE = "/music/lobby.wav";
    private static final float LOBBY = 0.55f;
    private static final float IN_GAME = 0.18f;
    private static final int CHUNK = 4096;

    private final Sounds sounds;
    private volatile float volume = LOBBY;
    private Thread player;

    BackgroundMusic(Sounds sounds) {
        this.sounds = sounds;
    }

    /** 처음 한 번 부른다 */
    synchronized void start() {
        if (player != null) {
            return;
        }
        player = new Thread(this::run, "music");
        player.setDaemon(true);
        player.start();
    }

    /** 게임 중이면 작게 */
    void setInGame(boolean inGame) {
        volume = inGame ? IN_GAME : LOBBY;
    }

    float volume() {
        return volume;
    }

    private void run() {
        try (InputStream raw = BackgroundMusic.class.getResourceAsStream(RESOURCE)) {
            if (raw == null) {
                return;
            }
            AudioInputStream in = AudioSystem.getAudioInputStream(new java.io.BufferedInputStream(raw));
            AudioFormat format = in.getFormat();
            byte[] pcm = readAll(in);
            if (format.getSampleSizeInBits() != 16 || format.isBigEndian()) {
                return;
            }
            try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                line.open(format, CHUNK * 8);
                line.start();
                byte[] chunk = new byte[CHUNK];
                while (true) {
                    for (int pos = 0; pos < pcm.length; pos += CHUNK) {
                        while (sounds.isMuted()) {
                            line.flush();
                            Thread.sleep(150);
                        }
                        int n = Math.min(CHUNK, pcm.length - pos);
                        scale(pcm, pos, chunk, n, volume);
                        line.write(chunk, 0, n);
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            // 음원을 읽을 수 없거나 소리 장치가 없음: 게임은 계속한다
            System.err.println("[클라이언트] 배경음악을 끕니다: " + e.getMessage());
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        in.transferTo(out);
        return out.toByteArray();
    }

    /** 16비트 리틀엔디언 소리 크기 조절 */
    static void scale(byte[] src, int from, byte[] dst, int length, float gain) {
        for (int i = 0; i + 1 < length; i += 2) {
            int s = (short) ((src[from + i] & 0xFF) | (src[from + i + 1] << 8));
            int v = Math.round(s * gain);
            dst[i] = (byte) v;
            dst[i + 1] = (byte) (v >> 8);
        }
    }
}
