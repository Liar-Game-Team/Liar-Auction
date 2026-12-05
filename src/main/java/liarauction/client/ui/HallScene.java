package liarauction.client.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.MultipleGradientPaint;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * 경매장 한 장면 (#76). 금테 네모 안에 벽·바닥·작품·경매사·참가자를 한 그림처럼 그린다.
 * <pre>
 *   ┌──────────────────────────────────┐
 *   │  경매사   [작품 액자]  제목·현재가 │  ← 뒤쪽 벽 (조명)
 *   │  (연단)   [말풍선]                │  ← 벽이 바닥으로 자연스럽게 이어짐 (띠 없음)
 *   │    🐻        🐰        🦊        │  ← 앞쪽 바닥, 경매사를 바라보는 뒷모습
 *   └──────────────────────────────────┘
 * </pre>
 * 쉬는 시간 그림판·결과를 볼 때는 그 화면이 네모 안을 다 쓰고 경매사·자리는 숨긴다.
 */
final class HallScene extends JPanel {

    /** 금테 두께 */
    static final int FRAME = 8;

    private final JComponent stage;
    private final HostPanel host;
    private final JComponent seats;
    private boolean full;
    private BufferedImage cache;

    HallScene(JComponent stage, HostPanel host, JComponent seats) {
        this.stage = stage;
        this.host = host;
        this.seats = seats;
        setOpaque(true);
        setLayout(new SceneLayout());
        // 먼저 넣은 것이 위에 그려진다
        add(stage);
        add(seats);
        add(host);
    }

    /** 그림판·결과처럼 장면 전체를 쓸 때 */
    void setFull(boolean full) {
        this.full = full;
        host.setVisible(!full);
        seats.setVisible(!full);
        revalidate();
        repaint();
    }

    boolean isFull() {
        return full;
    }

    /** 벽에서 바닥으로 넘어가는 높이 (장면 안 좌표) */
    static int floorY(int h) {
        return (int) (h * 0.60);
    }

    private final class SceneLayout implements LayoutManager {
        @Override
        public void layoutContainer(Container parent) {
            int x0 = FRAME + 4;
            int y0 = FRAME + 4;
            int w = parent.getWidth() - 2 * x0;
            int h = parent.getHeight() - 2 * y0;
            if (full) {
                stage.setBounds(x0, y0, w, h);
                return;
            }
            // 작품: 뒤쪽 벽 오른쪽 넓게
            stage.setBounds(x0 + (int) (w * 0.22), y0 + (int) (h * 0.05), (int) (w * 0.76), (int) (h * 0.50));
            // 경매사: 작품 왼쪽, 벽 앞 연단 (바닥에 섬)
            int fs = Math.max(110, Math.min((int) (w * 0.20), (int) (h * 0.40)));
            int fx = x0 + Math.max(0, (int) (w * 0.11) - fs / 2);
            int fy = y0 + (int) (h * 0.66) - fs;
            // 말풍선: 작품 아래, 경매사 쪽으로 꼬리
            int bx = fx + fs - 8;
            int by = y0 + (int) (h * 0.56);
            int bw = Math.min(HostPanel.BUBBLE_WIDTH, x0 + w - bx - 10);
            int bh = Math.max(60, Math.min(112, (int) (h * 0.17)));
            host.setBounds(0, 0, parent.getWidth(), parent.getHeight());
            host.place(new Rectangle(fx, fy, fs, fs), new Rectangle(bx, by, Math.max(0, bw), bh));
            // 참가자: 앞쪽 바닥
            int sh = Math.max(80, (int) (h * 0.21));
            seats.setBounds(x0 + (int) (w * 0.04), y0 + h - sh, (int) (w * 0.92), sh);
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            return new Dimension(700, 520);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(420, 360);
        }

        @Override
        public void addLayoutComponent(String name, java.awt.Component comp) {
        }

        @Override
        public void removeLayoutComponent(java.awt.Component comp) {
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (cache == null || cache.getWidth() != w || cache.getHeight() != h) {
            cache = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = cache.createGraphics();
            paintScene(g2, w, h);
            g2.dispose();
        }
        g.drawImage(cache, 0, 0, null);
    }

    /** 장면 배경: 벽 → 바닥이 띠 없이 그라데이션으로 이어지고, 작품과 연단에 조명 */
    static void paintScene(Graphics2D g, int w, int h) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int floor = floorY(h);
        int blend = (int) (h * 0.10);
        Color wallTop = new Color(0x2E, 0x24, 0x1B);
        Color wallLow = new Color(0x22, 0x1A, 0x14);
        Color carpetFar = new Color(0x4A, 0x12, 0x1C);
        Color carpetNear = new Color(0x6E, 0x1A, 0x28);
        // 벽
        g.setPaint(new GradientPaint(0, 0, wallTop, 0, floor - blend, wallLow));
        g.fillRect(0, 0, w, floor - blend);
        // 벽 → 바닥 (부드럽게)
        g.setPaint(new GradientPaint(0, floor - blend, wallLow, 0, floor + blend, carpetFar));
        g.fillRect(0, floor - blend, w, 2 * blend);
        // 바닥 (가까울수록 밝은 카펫)
        g.setPaint(new GradientPaint(0, floor + blend, carpetFar, 0, h, carpetNear));
        g.fillRect(0, floor + blend, w, h - floor - blend);
        // 가운데 통로 (원근, 가장자리 선 없이 살짝 어둡게)
        Polygon aisle = new Polygon(
                new int[] {(int) (w * 0.42), (int) (w * 0.58), (int) (w * 0.72), (int) (w * 0.28)},
                new int[] {floor, floor, h, h}, 4);
        g.setPaint(new GradientPaint(0, floor, new Color(0, 0, 0, 0), 0, h, new Color(0, 0, 0, 45)));
        g.fillPolygon(aisle);

        // 조명: 작품 위, 경매사 위
        spot(g, w * 0.60f, h * 0.02f, Math.max(w, h) * 0.55f, 70);
        spot(g, w * 0.11f, h * 0.10f, Math.max(w, h) * 0.30f, 45);

        // 가장자리 어둡게
        g.setPaint(new RadialGradientPaint(new Point2D.Float(w / 2f, h * 0.45f), Math.max(w, h) * 0.70f,
                new float[] {0.6f, 1f}, new Color[] {new Color(0, 0, 0, 0), new Color(0, 0, 0, 120)}));
        g.fillRect(0, 0, w, h);

        // 금테
        g.setStroke(new BasicStroke(2f));
        g.setColor(Theme.GOLD_DIM);
        g.drawRect(1, 1, w - 3, h - 3);
        g.setStroke(new BasicStroke(4f));
        g.setColor(Theme.GOLD);
        g.drawRect(5, 5, w - 11, h - 11);
        g.setStroke(new BasicStroke(1f));
        g.setColor(Theme.GOLD_DIM);
        g.drawRect(FRAME, FRAME, w - 2 * FRAME - 1, h - 2 * FRAME - 1);
    }

    private static void spot(Graphics2D g, float cx, float cy, float radius, int alpha) {
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), radius,
                new float[] {0f, 0.4f, 1f},
                new Color[] {new Color(255, 214, 150, alpha), new Color(255, 190, 120, alpha / 3), new Color(0, 0, 0, 0)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g.fillRect(0, 0, (int) (cx + radius), (int) (cy + radius));
    }
}
