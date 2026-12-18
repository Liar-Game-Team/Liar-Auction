package liarauction.client.ui;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.MultipleGradientPaint;
import java.util.Objects;
import java.util.function.LongSupplier;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * 작품 공개 때 창 전체를 덮은 붉은 벨벳 커튼이 가운데서 양쪽으로 열린다 (#73, #114).
 * 열리는 동안에는 클릭을 막고, 다 열리면 {@link #setOnOpened} 동작을 부른다 (경매사가 작품 소개).
 */
final class FullScreenReveal extends JPanel {
    static final Color CURTAIN = new Color(0x8E, 0x14, 0x22);
    private static final Color FOLD_DARK = new Color(0x4A, 0x07, 0x10);
    private static final Color FOLD_LIGHT = new Color(0xB0, 0x24, 0x33);
    /** 닫힌 채로 잠깐 + 열리는 시간 */
    private static final long HOLD_NANOS = 250_000_000L;
    static final long REVEAL_NANOS = 2_000_000_000L;
    private Runnable onOpened = () -> { };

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

    /** 커튼이 다 열렸을 때 (clear()로 멈추면 부르지 않음) */
    void setOnOpened(Runnable action) {
        onOpened = action;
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
            onOpened.run();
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
        double t = Math.min(1, Math.max(0, (elapsed - HOLD_NANOS) / (double) (REVEAL_NANOS - HOLD_NANOS)));
        double open = t * t * (3 - 2 * t);
        int half = (getWidth() + 1) / 2;
        // 열릴수록 커튼 폭이 줄고 주름이 촘촘해진다
        int width = (int) Math.round(half * (1 - 0.9 * open));
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            paintHalf(g, 0, width, true);
            paintHalf(g, getWidth() - width, width, false);
            // 위쪽 휘장 (경매장 휘장과 이어지게)
            g.setPaint(new GradientPaint(0, 0, FOLD_LIGHT, 0, HallScene.VALANCE, FOLD_DARK));
            g.fillRect(0, 0, getWidth(), HallScene.VALANCE);
            g.setColor(Theme.GOLD);
            g.fillRect(0, HallScene.VALANCE - 4, getWidth(), 4);
        } finally {
            g.dispose();
        }
    }

    /** 커튼 한쪽: 세로 주름(밝고 어두운 줄), 아래 금색 술, 가운데 쪽 그림자 */
    private void paintHalf(Graphics2D g, int x, int width, boolean left) {
        if (width <= 0) {
            return;
        }
        int h = getHeight();
        float fold = Math.max(10f, 46f * width / Math.max(1, (getWidth() + 1) / 2f));
        g.setPaint(new LinearGradientPaint(x, 0, x + fold, 0, new float[] {0f, 0.5f, 1f},
                new Color[] {FOLD_DARK, FOLD_LIGHT, FOLD_DARK}, MultipleGradientPaint.CycleMethod.REPEAT));
        g.fillRect(x, 0, width, h);
        int edge = left ? x + width : x;
        g.setPaint(new GradientPaint(edge, 0, new Color(0, 0, 0, 120), left ? edge - 40 : edge + 40, 0,
                new Color(0, 0, 0, 0)));
        g.fillRect(left ? edge - 40 : edge, 0, 40, h);
        g.setColor(Theme.GOLD);
        g.fillRect(x, h - 16, width, 6);
        g.setColor(Theme.GOLD_DIM);
        for (int fx = x + 3; fx < x + width; fx += 7) {
            g.drawLine(fx, h - 10, fx, h - 2);
        }
    }
}
