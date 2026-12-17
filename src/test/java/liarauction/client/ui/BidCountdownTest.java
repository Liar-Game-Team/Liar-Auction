package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BidCountdownTest {

    private static final long SECOND = 1_000_000_000L;
    private long now;
    private final BidCountdown countdown = new BidCountdown(() -> now);

    @Test
    void countsFiveSecondsFromTheLastBid() {
        assertEquals(-1, countdown.secondsLeft(), "경매 전");
        countdown.auction(20);
        assertEquals(20, countdown.secondsLeft());

        countdown.bid();
        assertEquals(5, countdown.secondsLeft());
        assertTrue(countdown.idleFirst());
        now += 3 * SECOND;
        countdown.auction(17);
        assertEquals(2, countdown.secondsLeft(), "PHASE가 와도 5초는 이어서 센다");
        countdown.bid();
        assertEquals(5, countdown.secondsLeft(), "다시 입찰하면 5초부터");
    }

    @Test
    void usesThePhaseTimeWhenItEndsFirstOrTheBidIsCancelled() {
        countdown.auction(3);
        countdown.bid();
        assertEquals(3, countdown.secondsLeft());
        assertFalse(countdown.idleFirst());

        countdown.auction(12);
        countdown.bidCancelled();
        assertEquals(12, countdown.secondsLeft(), "입찰이 취소되면 경매 시간만 센다");
        countdown.stop();
        assertEquals(-1, countdown.secondsLeft());
        countdown.auction(20);
        assertEquals(20, countdown.secondsLeft(), "지난 라운드의 입찰은 잊는다");
    }
}
