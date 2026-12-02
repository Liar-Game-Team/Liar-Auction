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

    /** 그림판 한 변 (칸이 정사각형이 되도록 가로·세로 중 짧은 쪽) */
    int side() {
        return Math.min(getWidth(), getHeight());
    }

    private int left() {
        return (getWidth() - side()) / 2;
    }

    private int top() {
        return (getHeight() - side()) / 2;
    }

    private void draw(MouseEvent event) {
        int side = side();
        int px = event.getX() - left();
        int py = event.getY() - top();
        if (!editable || side <= 0 || px < 0 || py < 0 || px >= side || py >= side) {
            return;
        }
        int x = px * PixelDrawing.SIZE / side;
        int y = py * PixelDrawing.SIZE / side;
        pixels[y * PixelDrawing.SIZE + x] = (char) ('0' + selectedColor);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        int side = side();
        if (side <= 0) {
            return;
        }
        Graphics g = g0.create(left(), top(), side, side);
        try {
            paintDrawing(g, drawing(), side, side);
            if (editable) {
                g.setColor(new Color(0xCC, 0xCC, 0xCC));
                for (int i = 0; i <= PixelDrawing.SIZE; i++) {
                    int at = Math.min(side - 1, i * side / PixelDrawing.SIZE);
                    g.drawLine(at, 0, at, side);
                    g.drawLine(0, at, side, at);
                }
            }
        } finally {
            g.dispose();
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
