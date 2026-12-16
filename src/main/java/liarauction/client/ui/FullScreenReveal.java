package liarauction.client.ui;

import java.awt.Color;
import java.awt.Graphics;
import java.util.Objects;
import java.util.function.LongSupplier;
import javax.swing.JPanel;
import javax.swing.Timer;

/** Full-screen curtain that blocks input while an artwork is revealed. */
final class FullScreenReveal extends JPanel {
    static final Color CURTAIN = new Color(0xF5F2E9);
    private static final long REVEAL_NANOS = 1_200_000_000L;

    private final LongSupplier nanoTime;
    private final Timer timer;
    private long revealStarted;
    private boolean active;

    FullScreenReveal() {
        this(System::nanoTime);
    }

    FullScreenReveal(LongSupplier nanoTime) {
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        timer = new Timer(40, event -> tickAnimation());
        setOpaque(false);
        setVisible(false);
    }

    void startReveal() {
        revealStarted = nanoTime.getAsLong();
        active = true;
        setVisible(true);
        timer.restart();
        repaint();
    }

    void clear() {
        timer.stop();
        active = false;
        setVisible(false);
        repaint();
    }

    boolean isActive() {
        return active;
    }

    void tickAnimation() {
        if (!active) {
            return;
        }
        if (nanoTime.getAsLong() - revealStarted >= REVEAL_NANOS) {
            clear();
        } else {
            repaint();
        }
    }

    @Override
    public boolean contains(int x, int y) {
        return active && super.contains(x, y);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (!active || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        long elapsed = Math.max(0, nanoTime.getAsLong() - revealStarted);
        int coverHeight = (int) (getHeight() * Math.max(0.0, 1.0 - (double) elapsed / REVEAL_NANOS));
        if (coverHeight > 0) {
            graphics.setColor(CURTAIN);
            graphics.fillRect(0, 0, getWidth(), coverHeight);
            graphics.setColor(new Color(0xCDC7B9));
            graphics.drawLine(0, coverHeight - 1, getWidth(), coverHeight - 1);
        }
    }
}
