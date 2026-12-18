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
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import liarauction.common.ArtworkCatalog;
import liarauction.common.PixelDrawing;

/** 작품의 공개 이미지. 등급과 실제 가치는 사용하지 않는다. */
final class ArtworkCanvas extends JPanel {
    private static final BufferedImage[] ARTWORK_IMAGES = loadArtworkImages();
    private int artworkIndex = -1;
    private PixelDrawing playerDrawing;

    ArtworkCanvas() {
        setOpaque(false);
        setPreferredSize(new Dimension(200, 150));
    }

    void showArtwork(String title, String artist) {
        playerDrawing = null;
        artworkIndex = indexOf(title, artist);
        // 그림마다 비율이 달라 액자 크기를 다시 잡는다
        revalidate();
        repaint();
    }

    void showDrawing(PixelDrawing drawing) {
        playerDrawing = Objects.requireNonNull(drawing, "drawing");
        artworkIndex = -1;
        revalidate();
        repaint();
    }

    /** 지금 그림의 가로/세로 비율 (액자를 그림에 맞춘다). 픽셀 그림은 정사각형, 그림이 없으면 4:3 */
    double aspect() {
        if (playerDrawing != null) {
            return 1.0;
        }
        if (artworkIndex >= 0 && artworkIndex < ARTWORK_IMAGES.length) {
            return ARTWORK_IMAGES[artworkIndex].getWidth() / (double) ARTWORK_IMAGES[artworkIndex].getHeight();
        }
        return 4 / 3.0;
    }

    void clear() {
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
            // 액자가 그림 비율에 맞으므로 여백 없이 꽉 채운다 (#114)
            double aspect = aspect();
            int width = (int) Math.min(getWidth(), Math.round(getHeight() * aspect));
            int height = (int) Math.round(width / aspect);
            int x = (getWidth() - width) / 2;
            int y = (getHeight() - height) / 2;
            if (playerDrawing != null) {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                g.translate(x, y);
                PixelCanvas.paintDrawing(g, playerDrawing, width, height);
            } else {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(ARTWORK_IMAGES[artworkIndex], x, y, width, height, null);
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
                BufferedImage image = ImageIO.read(input);
                if (image == null) {
                    throw new IllegalStateException("Unsupported artwork image resource: " + resource);
                }
                images[i] = trimDarkEdges(image);
            } catch (IOException e) {
                throw new IllegalStateException("Unable to load artwork image resource: " + resource, e);
            }
        }
        return images;
    }

    /** 이 밝기보다 어두운 줄은 사진 가장자리의 검은 테두리로 본다 */
    private static final int DARK_EDGE = 28;

    /** 미술관 사진 가장자리의 검은 테두리를 잘라낸다 (#114). 그림 안쪽까지는 자르지 않는다 */
    static BufferedImage trimDarkEdges(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int maxX = w / 12;
        int maxY = h / 12;
        int left = 0;
        while (left < maxX && darkColumn(image, left)) {
            left++;
        }
        int right = 0;
        while (right < maxX && darkColumn(image, w - 1 - right)) {
            right++;
        }
        int top = 0;
        while (top < maxY && darkRow(image, top)) {
            top++;
        }
        int bottom = 0;
        while (bottom < maxY && darkRow(image, h - 1 - bottom)) {
            bottom++;
        }
        if (left + right + top + bottom == 0) {
            return image;
        }
        // 가장자리 한 줄은 테두리와 섞여 있으므로 1픽셀 더
        left = left > 0 ? left + 1 : 0;
        right = right > 0 ? right + 1 : 0;
        top = top > 0 ? top + 1 : 0;
        bottom = bottom > 0 ? bottom + 1 : 0;
        return image.getSubimage(left, top, w - left - right, h - top - bottom);
    }

    private static boolean darkColumn(BufferedImage image, int x) {
        long sum = 0;
        int n = 0;
        for (int y = 0; y < image.getHeight(); y += 4, n++) {
            sum += brightness(image.getRGB(x, y));
        }
        return sum / n < DARK_EDGE;
    }

    private static boolean darkRow(BufferedImage image, int y) {
        long sum = 0;
        int n = 0;
        for (int x = 0; x < image.getWidth(); x += 4, n++) {
            sum += brightness(image.getRGB(x, y));
        }
        return sum / n < DARK_EDGE;
    }

    private static int brightness(int rgb) {
        return (((rgb >> 16) & 0xFF) * 3 + ((rgb >> 8) & 0xFF) * 6 + (rgb & 0xFF)) / 10;
    }

    /** 작은 그림 칸: 비율을 지키고 남는 칸은 비워 둔다 (카드 배경이 보이게) */
    private static void paintArtwork(Graphics2D g, BufferedImage image) {
        double scale = Math.min(240.0 / image.getWidth(), 180.0 / image.getHeight());
        int width = (int) Math.round(image.getWidth() * scale);
        int height = (int) Math.round(image.getHeight() * scale);
        g.drawImage(image, (240 - width) / 2, (180 - height) / 2, width, height, null);
    }
}
