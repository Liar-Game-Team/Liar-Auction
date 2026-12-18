package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class FullScreenRevealTest {

    @Test
    void velvetCurtainOpensFromTheMiddleThenCallsBack() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicLong time = new AtomicLong();
            AtomicInteger opened = new AtomicInteger();
            FullScreenReveal reveal = new FullScreenReveal(time::get);
            reveal.setOnOpened(opened::incrementAndGet);
            reveal.setSize(300, 200);

            reveal.startReveal();
            assertTrue(reveal.isActive());
            assertTrue(reveal.contains(299, 199));
            assertTrue(opaque(pixel(reveal, 150, 100)), "처음엔 가운데까지 덮음");
            assertTrue(opaque(pixel(reveal, 5, 100)));

            time.set(FullScreenReveal.REVEAL_NANOS / 2);
            reveal.tickAnimation();
            assertEquals(0, pixel(reveal, 150, 100), "가운데부터 열림");
            assertTrue(opaque(pixel(reveal, 5, 100)), "양쪽 끝은 아직 커튼");
            assertTrue(opaque(pixel(reveal, 295, 100)));
            assertEquals(0, opened.get());

            time.set(FullScreenReveal.REVEAL_NANOS);
            reveal.tickAnimation();
            assertFalse(reveal.isActive());
            assertFalse(reveal.contains(150, 100));
            assertEquals(1, opened.get(), "다 열리면 경매사가 말한다");

            reveal.startReveal();
            reveal.clear();
            assertEquals(1, opened.get(), "중간에 멈추면 부르지 않는다");
        });
    }

    private static boolean opaque(int argb) {
        return (argb >>> 24) == 0xFF;
    }

    private static int pixel(FullScreenReveal reveal, int x, int y) {
        BufferedImage image = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try {
            reveal.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image.getRGB(x, y);
    }
}
