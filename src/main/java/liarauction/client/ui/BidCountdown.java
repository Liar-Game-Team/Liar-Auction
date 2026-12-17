package liarauction.client.ui;

import java.util.function.LongSupplier;
import liarauction.common.GameConfig;

/**
 * 경매가 끝날 때까지 남은 시간 (#99). 서버는 경매 전체 남은 시간만 보내므로, 입찰이 들어온 때부터
 * {@link GameConfig#BID_IDLE_SECONDS}초를 여기서 세고 둘 중 먼저 끝나는 쪽을 쓴다.
 * 화면 표시용이고 실제 낙찰은 서버가 정한다.
 */
final class BidCountdown {

    private static final long SECOND = 1_000_000_000L;

    private final LongSupplier nanoTime;
    private boolean running;
    private boolean hasBid;
    private long phaseEnd;
    private long idleEnd;

    BidCountdown(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    /** 경매 단계의 {@code PHASE} (1초마다 온다) */
    void auction(int secondsRemaining) {
        if (!running) {
            running = true;
            hasBid = false;
        }
        phaseEnd = nanoTime.getAsLong() + secondsRemaining * SECOND;
    }

    void stop() {
        running = false;
        hasBid = false;
    }

    /** 입찰이 들어옴: 5초를 다시 센다 */
    void bid() {
        hasBid = true;
        idleEnd = nanoTime.getAsLong() + GameConfig.BID_IDLE_SECONDS * SECOND;
    }

    /** 앞선 입찰자가 나가서 입찰이 취소됨: 다시 입찰이 올 때까지 5초를 세지 않는다 */
    void bidCancelled() {
        hasBid = false;
    }

    /** 추가 입찰이 없으면 이 시간 뒤 낙찰이면 true, 경매 시간이 먼저 끝나면 false */
    boolean idleFirst() {
        return running && hasBid && idleEnd - phaseEnd < 0;
    }

    /** 마감까지 남은 초 (올림), 경매 중이 아니면 -1 */
    int secondsLeft() {
        if (!running) {
            return -1;
        }
        long left = (idleFirst() ? idleEnd : phaseEnd) - nanoTime.getAsLong();
        return (int) Math.max(0, (left + SECOND - 1) / SECOND);
    }
}
