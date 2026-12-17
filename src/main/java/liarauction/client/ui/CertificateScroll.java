package liarauction.client.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.text.AttributedString;
import java.util.function.LongSupplier;
import javax.swing.JComponent;
import javax.swing.Timer;

/**
 * 감정서 두루마리 (#13). 감정서를 쓰면 경매장 위에 양피지 두루마리가 위에서 아래로 펴지며 감정 결과가 나온다.
 * 나에게만 보이고(ITEM_RESULT는 본인에게만 옴), 누르거나 경매가 시작되면 닫힌다 (#94).
 * 내용은 소문/아이템 기록에도 남는다.
 */
public final class CertificateScroll extends JComponent {

    /** 두루마리 크기: 작품 그림을 가리지 않게 제목·현재가 칸만 덮을 만큼 (#94) */
    static final Dimension SIZE = new Dimension(316, 320);
    /** 다 펴지는 시간 */
    static final long UNROLL_NANOS = 700_000_000L;

    private static final Color PAPER = new Color(0xF1, 0xE3, 0xC2);
    private static final Color PAPER_DARK = new Color(0xD9, 0xC3, 0x95);
    private static final Color ROD = new Color(0x6B, 0x41, 0x26);
    private static final Color INK = new Color(0x3A, 0x2A, 0x1C);
    private static final Color SEAL = new Color(0x8E, 0x1F, 0x2B);

    private final LongSupplier nanoTime;
    private final Timer timer;
    private String artwork = "";
    private String text = "";
    private long started;

    public CertificateScroll() {
        this(System::nanoTime);
    }

    CertificateScroll(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
        setOpaque(false);
        setPreferredSize(SIZE);
        setVisible(false);
        timer = new Timer(16, e -> {
            repaint();
            if (progress() >= 1.0) {
                ((Timer) e.getSource()).stop();
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                close();
            }
        });
        setToolTipText("누르면 닫힙니다");
    }

    /** 두루마리를 펴서 감정 결과를 보여 준다 */
    public void unroll(String artworkTitle, String resultText) {
        this.artwork = artworkTitle == null ? "" : artworkTitle;
        this.text = resultText == null ? "" : resultText;
        started = nanoTime.getAsLong();
        setVisible(true);
        timer.restart();
        repaint();
    }

    public void close() {
        timer.stop();
        setVisible(false);
    }

    /** 펴진 정도 0~1 */
    double progress() {
        return Math.min(1.0, Math.max(0, nanoTime.getAsLong() - started) / (double) UNROLL_NANOS);
    }

    String text() {
        return text;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int rodH = 18;
            double t = progress();
            double eased = 1 - Math.pow(1 - t, 3);
            int paperTop = rodH / 2;
            int fullPaper = h - rodH - paperTop;
            int paperH = (int) (fullPaper * eased);

            // 종이 (펴진 만큼만)
            g.setPaint(new GradientPaint(0, paperTop, PAPER, 0, paperTop + fullPaper, PAPER_DARK));
            g.fillRect(14, paperTop, w - 28, paperH);
            g.setColor(new Color(0x9C, 0x7A, 0x48));
            g.setStroke(new BasicStroke(1f));
            g.drawRect(14, paperTop, w - 29, paperH);

            // 글자 (종이 안쪽만)
            Graphics2D clip = (Graphics2D) g.create();
            clip.clipRect(14, paperTop, w - 28, paperH);
            int x = 34;
            int y = paperTop + 40;
            clip.setColor(INK);
            clip.setFont(Theme.TITLE.deriveFont(24f));
            drawCentered(clip, "감 정 서", w / 2, y);
            y += 26;
            clip.setFont(Theme.BOLD);
            if (!artwork.isEmpty()) {
                drawCentered(clip, "「" + artwork + "」", w / 2, y);
                y += 14;
            }
            clip.setColor(new Color(0x9C, 0x7A, 0x48));
            clip.drawLine(x, y, w - x, y);
            y += 26;
            clip.setColor(INK);
            y = drawWrapped(clip, text, Theme.BODY.deriveFont(15f), x, y, w - 2 * x);
            // 도장
            clip.setColor(SEAL);
            clip.setStroke(new BasicStroke(2.2f));
            int sx = w - 92;
            int sy = paperTop + fullPaper - 70;
            clip.drawOval(sx, sy, 50, 50);
            clip.setFont(Theme.BOLD.deriveFont(13f));
            drawCentered(clip, "감정", sx + 25, sy + 22);
            drawCentered(clip, "완료", sx + 25, sy + 38);
            clip.dispose();

            // 위아래 두루마리 봉 (아래 봉은 펴지는 끝을 따라 내려온다)
            paintRod(g, 0, 0, w, rodH);
            paintRod(g, 0, paperTop + paperH - rodH / 2, w, rodH);
        } finally {
            g.dispose();
        }
    }

    private static void paintRod(Graphics2D g, int x, int y, int w, int h) {
        g.setPaint(new GradientPaint(0, y, new Color(0x8A, 0x58, 0x34), 0, y + h, new Color(0x3E, 0x24, 0x14)));
        g.fillRoundRect(x + 6, y, w - 12, h, h, h);
        g.setColor(Theme.GOLD);
        g.fillOval(x, y - 2, h + 4, h + 4);
        g.fillOval(x + w - h - 4, y - 2, h + 4, h + 4);
        g.setColor(ROD);
        g.drawRoundRect(x + 6, y, w - 12, h, h, h);
    }

    private static void drawCentered(Graphics2D g, String s, int cx, int baseline) {
        g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2, baseline);
    }

    /** 폭에 맞춰 줄바꿈해서 쓰고, 다음 줄 위치를 돌려준다 */
    private static int drawWrapped(Graphics2D g, String s, Font font, int x, int y, int width) {
        if (s.isEmpty()) {
            return y;
        }
        AttributedString attributed = new AttributedString(s);
        attributed.addAttribute(TextAttribute.FONT, font);
        LineBreakMeasurer measurer = new LineBreakMeasurer(attributed.getIterator(), g.getFontRenderContext());
        while (measurer.getPosition() < s.length()) {
            TextLayout line = measurer.nextLayout(width);
            y += (int) line.getAscent();
            line.draw(g, x, y);
            y += (int) (line.getDescent() + line.getLeading() + 4);
        }
        return y;
    }
}
