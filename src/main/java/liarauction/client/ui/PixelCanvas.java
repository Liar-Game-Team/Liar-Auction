package liarauction.client.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.JPanel;
import liarauction.common.PixelDrawing;

/** 그리기 화면과 후보 미리보기에서 공유하는 픽셀 렌더링. */
final class PixelCanvas extends JPanel {
    static final List<Color> PALETTE = List.of(
        Color.WHITE, new Color(0x282828), new Color(0xD15252), new Color(0xE2B44C),
        new Color(0x5E9A61), new Color(0x547DB3), new Color(0x9B6DB3)
    );
    private final char[] pixels = PixelDrawing.BLANK.toCharArray();
    private int selectedColor = 1;
    private final boolean editable;

    PixelCanvas(boolean editable) {
        this.editable = editable;
        setPreferredSize(new Dimension(256, 256));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                draw(event);
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                draw(event);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    void setSelectedColor(int color) {
        if (color < 0 || color >= PALETTE.size()) {
            throw new IllegalArgumentException("알 수 없는 색상: " + color);
        }
        selectedColor = color;
    }

    void setDrawing(PixelDrawing drawing) {
        drawing.pixels().getChars(0, pixels.length, pixels, 0);
        repaint();
    }

    PixelDrawing drawing() {
        return new PixelDrawing(new String(pixels));
    }

    private void draw(MouseEvent event) {
        if (!editable || getWidth() <= 0 || getHeight() <= 0
                || event.getX() < 0 || event.getY() < 0
                || event.getX() >= getWidth() || event.getY() >= getHeight()) {
            return;
        }
        int x = event.getX() * PixelDrawing.SIZE / getWidth();
        int y = event.getY() * PixelDrawing.SIZE / getHeight();
        pixels[y * PixelDrawing.SIZE + x] = (char) ('0' + selectedColor);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        paintDrawing(g, drawing(), getWidth(), getHeight());
        if (editable) {
            g.setColor(new Color(0xCC, 0xCC, 0xCC));
            for (int i = 0; i <= PixelDrawing.SIZE; i++) {
                int x = i * getWidth() / PixelDrawing.SIZE;
                int y = i * getHeight() / PixelDrawing.SIZE;
                g.drawLine(x, 0, x, getHeight());
                g.drawLine(0, y, getWidth(), y);
            }
        }
    }

    static void paintDrawing(Graphics g, PixelDrawing drawing, int width, int height) {
        String pixels = drawing.pixels();
        for (int row = 0; row < PixelDrawing.SIZE; row++) {
            for (int column = 0; column < PixelDrawing.SIZE; column++) {
                int x = column * width / PixelDrawing.SIZE;
                int y = row * height / PixelDrawing.SIZE;
                int right = (column + 1) * width / PixelDrawing.SIZE;
                int bottom = (row + 1) * height / PixelDrawing.SIZE;
                g.setColor(PALETTE.get(pixels.charAt(row * PixelDrawing.SIZE + column) - '0'));
                g.fillRect(x, y, right - x, bottom - y);
            }
        }
    }
}
