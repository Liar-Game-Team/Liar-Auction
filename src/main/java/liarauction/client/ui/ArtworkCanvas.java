package liarauction.client.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.function.LongSupplier;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.Timer;
import liarauction.common.ArtworkCatalog;
import liarauction.common.PixelDrawing;

/** 작품의 공개 이미지. 등급과 실제 가치는 사용하지 않는다. */
final class ArtworkCanvas extends JPanel {
    private static final long REVEAL_NANOS = 1_200_000_000L;
    private static final BufferedImage[] ARTWORK_IMAGES = loadArtworkImages();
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
        if (drawing == null && (artworkIndex < 0 || artworkIndex >= ARTWORK_IMAGES.length)) {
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
            paintArtwork(g, ARTWORK_IMAGES[artworkIndex]);
        }
    }

    /** 목록 작품 번호, 목록에 없으면 -1 */
    static int indexOf(String title, String artist) {
        return ArtworkCatalog.ENTRIES.indexOf(new ArtworkCatalog.Entry(title, artist));
    }

    private static BufferedImage[] loadArtworkImages() {
        BufferedImage[] images = new BufferedImage[ArtworkCatalog.ENTRIES.size()];
        for (int i = 0; i < images.length; i++) {
            String resource = String.format("/artworks/artwork-%02d.jpg", i + 1);
            try (InputStream input = ArtworkCanvas.class.getResourceAsStream(resource)) {
                if (input == null) {
                    throw new IllegalStateException("Missing artwork image resource: " + resource);
                }
                images[i] = ImageIO.read(input);
                if (images[i] == null) {
                    throw new IllegalStateException("Unsupported artwork image resource: " + resource);
                }
            } catch (IOException e) {
                throw new IllegalStateException("Unable to load artwork image resource: " + resource, e);
            }
        }
        return images;
    }

    private static void paintArtwork(Graphics2D g, BufferedImage image) {
        g.setColor(Theme.WALL);
        g.fillRect(0, 0, 240, 180);
        double scale = Math.min(240.0 / image.getWidth(), 180.0 / image.getHeight());
        int width = (int) Math.round(image.getWidth() * scale);
        int height = (int) Math.round(image.getHeight() * scale);
        g.drawImage(image, (240 - width) / 2, (180 - height) / 2, width, height, null);
    }
}
