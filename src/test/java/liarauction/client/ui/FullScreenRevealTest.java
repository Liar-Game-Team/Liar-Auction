package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class FullScreenRevealTest {

    @Test
    void curtainCoversTheFullPanelRisesAndCanRestart() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicLong time = new AtomicLong();
            FullScreenReveal reveal = new FullScreenReveal(time::get);
            reveal.setSize(300, 200);

            reveal.startReveal();
            assertTrue(reveal.isActive());
            assertTrue(reveal.contains(299, 199));
            assertEquals(FullScreenReveal.CURTAIN.getRGB(), pixel(reveal, 10, 10));
            assertEquals(FullScreenReveal.CURTAIN.getRGB(), pixel(reveal, 150, 190));

            time.set(600_000_000L);
            reveal.tickAnimation();
            assertEquals(FullScreenReveal.CURTAIN.getRGB(), pixel(reveal, 10, 10));
            assertEquals(0, pixel(reveal, 150, 190));

            time.set(1_200_000_000L);
            reveal.tickAnimation();
            assertFalse(reveal.isActive());
            assertFalse(reveal.isVisible());
            assertFalse(reveal.contains(150, 100));
            assertEquals(0, pixel(reveal, 150, 100));

            reveal.startReveal();
            assertTrue(reveal.isActive());
            assertEquals(FullScreenReveal.CURTAIN.getRGB(), pixel(reveal, 150, 190));
            reveal.clear();
        });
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
