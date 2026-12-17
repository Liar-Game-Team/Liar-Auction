package liarauction.client.ui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.function.LongSupplier;
import javax.swing.JPanel;
import javax.swing.Timer;
import liarauction.common.GameConfig;
import liarauction.common.Protocol;

/**
 * 라운드가 끝나면 작품 위에 찍히는 도장 (#100): "낙찰!"과 낙찰자·가격, 아무도 사지 않으면 "유찰".
 * 서버가 결과를 보여 주는 {@link GameConfig#AUCTION_RESULT_SECONDS}초 안에 사라지고, 클릭은 아래 화면으로 그대로 지나간다.
 */
final class RoundStamp extends JPanel {

    private static final long SECOND = 1_000_000_000L;
    /** 도장이 커졌다가 쾅 찍히는 시간 */
    private static final long PRESS = SECOND * 18 / 100;
    private static final long FADE = SECOND * 3 / 10;
    static final long SHOW = SECOND * 27 / 10;

    private static final Color SOLD = new Color(0xE2, 0x3B, 0x3B);
    private static final Color PASSED = new Color(0xB8, 0xB0, 0xA4);

    private final LongSupplier nanoTime;
    private final Timer timer;
    private long startedAt;
    private String word = "";
    private String detail = "";
    private Color color = SOLD;

    RoundStamp() {
        this(System::nanoTime);
    }

    RoundStamp(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
        timer = new Timer(33, e -> tick());
        setOpaque(false);
        setVisible(false);
    }

    /** {@code ROUND_END} */
    void show(String winner, int price) {
        boolean sold = !Protocol.NONE.equals(winner);
        word = sold ? "낙찰!" : "유찰";
        detail = sold ? winner + " · " + GameConfig.money(price) : "아무도 사지 않았습니다";
        color = sold ? SOLD : PASSED;
        startedAt = nanoTime.getAsLong();
        setVisible(true);
        timer.restart();
        repaint();
    }

    void clear() {
        timer.stop();
        setVisible(false);
    }

    void tick() {
        if (nanoTime.getAsLong() - startedAt >= SHOW) {
            clear();
        } else {
            repaint();
        }
    }

    /** 찍힌 글자 (테스트용) */
    String text() {
        return word + " " + detail;
    }

    /** 클릭은 아래 화면이 받는다 */
    @Override
    public boolean contains(int x, int y) {
        return false;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        long elapsed = Math.max(0, nanoTime.getAsLong() - startedAt);
        double press = Math.min(1, (double) elapsed / PRESS);
        double fade = Math.max(0, Math.min(1, (double) (SHOW - elapsed) / FADE));
        Graphics2D g = (Graphics2D) g0.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setComposite(AlphaComposite.SrcOver.derive((float) (press * fade)));
            Font big = Theme.TITLE.deriveFont(Font.BOLD, 62f);
            Font small = Theme.BOLD.deriveFont(20f);
            FontMetrics bm = g.getFontMetrics(big);
            FontMetrics sm = g.getFontMetrics(small);
            int w = Math.max(bm.stringWidth(word), sm.stringWidth(detail)) + 56;
            int h = bm.getHeight() + sm.getHeight() + 26;
            // 크게 떠 있다가 제자리로 찍힘, 칸보다 크면 칸에 맞게 줄임
            double fit = Math.min(1, Math.min((getWidth() - 12) / (w + 16.0), (getHeight() - 12) / (h + w * 0.12)));
            double scale = Math.max(0.1, fit) * (1.7 - 0.7 * press);
            g.translate(getWidth() / 2.0, getHeight() / 2.0);
            g.rotate(Math.toRadians(-7));
            g.scale(scale, scale);
            g.setColor(new Color(0x16, 0x10, 0x0E, 215));
            g.fillRoundRect(-w / 2, -h / 2, w, h, 18, 18);
            g.setColor(color);
            g.setStroke(new BasicStroke(5f));
            g.drawRoundRect(-w / 2, -h / 2, w, h, 18, 18);
            g.setStroke(new BasicStroke(1.5f));
            g.drawRoundRect(-w / 2 + 7, -h / 2 + 7, w - 14, h - 14, 12, 12);
            g.setFont(big);
            int y = -h / 2 + 12 + bm.getAscent();
            g.drawString(word, -bm.stringWidth(word) / 2, y);
            g.setFont(small);
            g.setColor(Theme.TEXT);
            g.drawString(detail, -sm.stringWidth(detail) / 2, y + bm.getDescent() + sm.getAscent());
        } finally {
            g.dispose();
        }
    }
}
