package liarauction.client.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Objects;
import java.util.function.LongSupplier;
import javax.swing.JPanel;
import javax.swing.Timer;
import liarauction.common.ArtworkCatalog;
import liarauction.common.PixelDrawing;

/** 작품의 공개 이미지. 등급과 실제 가치는 사용하지 않는다. */
final class ArtworkCanvas extends JPanel {
    private static final long REVEAL_NANOS = 1_200_000_000L;
    private static final Color[] SKY = {
        new Color(0x263B62), new Color(0x667684), new Color(0xE2B76B), new Color(0xC37164),
        new Color(0xD5C2A6), new Color(0x9FB3BD), new Color(0xBA9B7B), new Color(0xD7BD8F),
        new Color(0x758E78), new Color(0xA1B2B7), new Color(0xCAD9DE), new Color(0xE0A476),
        new Color(0x2F3556), new Color(0xD1AA80), new Color(0x628A98), new Color(0x9A846C)
    };
    private int artworkIndex = -1;
    private PixelDrawing playerDrawing;
    private final LongSupplier nanoTime;
    private final Timer revealTimer;
    private long revealStarted;

    ArtworkCanvas() {
        this(System::nanoTime);
    }

    ArtworkCanvas(LongSupplier nanoTime) {
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        revealTimer = new Timer(40, null);
        revealTimer.addActionListener(event -> {
            if (this.nanoTime.getAsLong() - revealStarted >= REVEAL_NANOS) {
                revealTimer.stop();
            }
            repaint();
        });
        setOpaque(false);
        setPreferredSize(new Dimension(200, 150));
    }

    void showArtwork(String title, String artist) {
        playerDrawing = null;
        artworkIndex = indexOf(title, artist);
        startReveal(artworkIndex >= 0);
    }

    void showDrawing(PixelDrawing drawing) {
        playerDrawing = Objects.requireNonNull(drawing, "drawing");
        artworkIndex = -1;
        startReveal(true);
    }

    private void startReveal(boolean hasArtwork) {
        revealStarted = nanoTime.getAsLong();
        if (hasArtwork) {
            revealTimer.restart();
        } else {
            revealTimer.stop();
        }
        repaint();
    }

    void clear() {
        revealTimer.stop();
        artworkIndex = -1;
        playerDrawing = null;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if ((artworkIndex < 0 && playerDrawing == null) || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = Math.min(getWidth(), getHeight() * 4 / 3);
            int height = width * 3 / 4;
            g.translate((getWidth() - width) / 2, (getHeight() - height) / 2);
            g.scale(width / 240.0, height / 180.0);
            paintPicture(g, artworkIndex, playerDrawing);
            long elapsed = Math.max(0, nanoTime.getAsLong() - revealStarted);
            int coverHeight = (int) (180 * Math.max(0.0, 1.0 - (double) elapsed / REVEAL_NANOS));
            if (coverHeight > 0) {
                g.setColor(new Color(0xF5F2E9));
                g.fillRect(0, 0, 240, coverHeight);
                g.setColor(new Color(0xCDC7B9));
                g.drawLine(0, coverHeight - 1, 240, coverHeight - 1);
            }
        } finally {
            g.dispose();
        }
    }

    /**
     * 작품 그림 한 장을 240×180 좌표에 그린다 (경매 화면, 결과 카드, 보유 작품 창이 같이 쓴다).
     * 플레이어 그림이면 {@code drawing}, 아니면 {@link ArtworkCatalog#ENTRIES}의 번호 {@code artworkIndex}.
     */
    static void paintPicture(Graphics2D g, int artworkIndex, PixelDrawing drawing) {
        if (drawing == null && (artworkIndex < 0 || artworkIndex >= SKY.length)) {
            g.setColor(Theme.FIELD);
            g.fillRect(0, 0, 240, 180);
            return;
        }
        if (drawing != null) {
            g.setColor(Theme.WALL);
            g.fillRect(0, 0, 240, 180);
            Graphics2D square = (Graphics2D) g.create();
            try {
                // 픽셀 그림은 칸 사이에 이음선이 생기지 않게 안티앨리어싱 없이
                square.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                square.translate(30, 0);
                PixelCanvas.paintDrawing(square, drawing, 180, 180);
            } finally {
                square.dispose();
            }
        } else {
            g.setColor(SKY[artworkIndex]);
            g.fillRect(0, 0, 240, 180);
            if (artworkIndex < 4 || (artworkIndex >= 8 && artworkIndex < 12)) {
                paintLandscape(g, artworkIndex);
            } else if (artworkIndex < 8) {
                paintStillLife(g, artworkIndex - 4);
            } else {
                paintAbstract(g, artworkIndex - 12);
            }
        }
    }

    /** 목록 작품 번호, 목록에 없으면 -1 */
    static int indexOf(String title, String artist) {
        return ArtworkCatalog.ENTRIES.indexOf(new ArtworkCatalog.Entry(title, artist));
    }

    private static void paintLandscape(Graphics2D g, int index) {
        g.setColor(new Color(0xF5DEA9));
        g.fillOval(index % 2 == 0 ? 168 : 35, 18, 30, 30);
        g.setColor(new Color(0x485A5B));
        g.fillPolygon(new int[] {0, 60, 110, 165, 240, 240, 0},
                new int[] {115, 57, 108, 65, 110, 180, 180}, 7);
        g.setColor(index == 1 || index == 9 ? new Color(0x6C94A0) : new Color(0x776E50));
        g.fillRect(0, 125, 240, 55);
        g.setColor(new Color(0xE8D0A0));
        if (index == 8 || index == 10) {
            g.fillRect(91, 91, 55, 39);
            g.setColor(new Color(0x593D34));
            g.fillPolygon(new int[] {84, 119, 153}, new int[] {92, 63, 92}, 3);
        } else if (index == 11) {
            g.fillRect(110, 64, 21, 65);
            g.setColor(new Color(0x563C31));
            g.fillRect(106, 58, 29, 8);
        } else {
            for (int x = 12; x < 240; x += 38) {
                g.fillRect(x, 142 + (x % 3) * 5, 23, 2);
            }
        }
    }

    private static void paintStillLife(Graphics2D g, int variant) {
        g.setColor(new Color(0x765741));
        g.fillRect(0, 135, 240, 45);
        g.setColor(new Color(0xE9DAB5));
        g.fillOval(50, 128, 140, 18);
        g.setColor(new Color(0x5D7586));
        g.fillRoundRect(90, 60, 60, 75, 15, 15);
        g.setColor(new Color(0xD0B17A));
        if (variant == 0) {
            for (int x = 92; x <= 148; x += 18) {
                g.drawLine(120, 70, x, 35);
                g.fillOval(x - 9, 25, 18, 18);
            }
        } else if (variant == 1) {
            g.drawOval(142, 78, 28, 32);
        } else if (variant == 2) {
            g.fillOval(100, 72, 40, 40);
            g.setColor(new Color(0x514638));
            g.drawLine(120, 92, 120, 78);
            g.drawLine(120, 92, 132, 98);
        } else {
            g.fillOval(50, 112, 30, 27);
            g.fillOval(160, 112, 30, 27);
        }
    }

    private static void paintAbstract(Graphics2D g, int variant) {
        Color[] colors = {new Color(0xD3A449), new Color(0xA64E48), new Color(0x6E98A2),
                new Color(0xE6D7B5)};
        for (int i = 0; i < 7; i++) {
            g.setColor(colors[(i + variant) % colors.length]);
            int x = (i * 47 + variant * 17) % 205;
            int y = (i * 31 + variant * 23) % 145;
            if ((i + variant) % 2 == 0) {
                g.fillOval(x, y, 42 + variant * 4, 36 + i * 2);
            } else {
                g.fillRect(x, y, 24 + i * 3, 54);
            }
        }
    }
}
