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
            int bh = Math.max(76, Math.min(136, (int) (h * 0.19)));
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

    /**
     * 장면 배경 (실제 경매장처럼): 위에 붉은 휘장, 양옆 커튼, 무늬 벽과 기둥, 아래쪽 나무 벽판,
     * 원근이 있는 카펫과 가운데 통로, 경매사·작품을 비추는 조명, 관람석 앞 차단봉과 벨벳 줄.
     */
    static void paintScene(Graphics2D g, int w, int h) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int floor = floorY(h);
        int wainTop = floor - (int) (h * 0.12);

        // ── 벽: 따뜻한 나무색, 위쪽에 마름모 무늬
        g.setPaint(new GradientPaint(0, 0, new Color(0x3B, 0x2D, 0x21), 0, floor, new Color(0x26, 0x1C, 0x15)));
        g.fillRect(0, 0, w, floor);
        lattice(g, 0, 0, w, wainTop, Math.max(22, h / 22));
        // 기둥 (얕게 튀어나온 벽기둥)
        int pw = Math.max(14, w / 55);
        for (float px : new float[] {0.075f, 0.30f, 0.52f, 0.74f, 0.925f}) {
            pilaster(g, (int) (w * px) - pw / 2, 0, pw, wainTop);
        }
        // 아래쪽 나무 벽판 (금색 테 사각 몰딩)
        g.setPaint(new GradientPaint(0, wainTop, new Color(0x2B, 0x1F, 0x16), 0, floor, new Color(0x1E, 0x15, 0x10)));
        g.fillRect(0, wainTop, w, floor - wainTop);
        g.setColor(Theme.GOLD_DIM);
        g.fillRect(0, wainTop - 3, w, 3);
        g.setColor(new Color(255, 225, 160, 70));
        g.drawLine(0, wainTop - 3, w, wainTop - 3);
        int panel = Math.max(64, w / 9);
        for (int x = -panel / 3; x < w; x += panel) {
            int ph = floor - wainTop - 20;
            g.setColor(new Color(0, 0, 0, 80));
            g.drawRoundRect(x + 8, wainTop + 9, panel - 16, ph, 6, 6);
            g.setColor(new Color(201, 165, 75, 55));
            g.drawRoundRect(x + 9, wainTop + 10, panel - 16, ph, 6, 6);
        }
        // 걸레받이 + 카펫에 지는 그림자
        int bb = Math.max(5, h / 80);
        g.setColor(new Color(0x15, 0x0F, 0x0B));
        g.fillRect(0, floor - bb, w, bb);
        g.setColor(Theme.GOLD_DIM);
        g.drawLine(0, floor - bb, w, floor - bb);

        // ── 바닥: 원근이 있는 버건디 카펫
        g.setPaint(new GradientPaint(0, floor, new Color(0x40, 0x0E, 0x18), 0, h, new Color(0x7C, 0x1D, 0x2D)));
        g.fillRect(0, floor, w, h - floor);
        float vx = w / 2f;
        float vy = floor - h * 0.9f;
        float depth = (floor - h) / (vy - h);
        // 카펫 결 (멀수록 촘촘한 가로줄, 소실점으로 모이는 세로줄)
        g.setColor(new Color(0, 0, 0, 34));
        for (int i = 1; i < 16; i++) {
            int y = floor + (int) ((h - floor) * Math.pow(i / 16.0, 1.7));
            g.drawLine(0, y, w, y);
        }
        for (int i = -14; i <= 14; i++) {
            float bx = vx + i * w * 0.09f;
            g.drawLine(Math.round(bx + (vx - bx) * depth), floor, Math.round(bx), h);
        }
        // 가운데 통로: 밝은 카펫 + 금색 테두리 + 마름모 무늬
        float near = w * 0.17f;
        float far = near * (1 - depth);
        Polygon aisle = new Polygon(
                new int[] {Math.round(vx - far), Math.round(vx + far), Math.round(vx + near), Math.round(vx - near)},
                new int[] {floor, floor, h, h}, 4);
        g.setPaint(new GradientPaint(0, floor, new Color(0x5A, 0x14, 0x20), 0, h, new Color(0x96, 0x28, 0x38)));
        g.fillPolygon(aisle);
        g.setStroke(new BasicStroke(2f));
        g.setColor(new Color(201, 165, 75, 150));
        g.drawLine(Math.round(vx - far), floor, Math.round(vx - near), h);
        g.drawLine(Math.round(vx + far), floor, Math.round(vx + near), h);
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(201, 165, 75, 70));
        float inset = 0.80f;
        g.drawLine(Math.round(vx - far * inset), floor, Math.round(vx - near * inset), h);
        g.drawLine(Math.round(vx + far * inset), floor, Math.round(vx + near * inset), h);
        for (int i = 0; i < 6; i++) {
            double t0 = Math.pow((i + 0.5) / 6.0, 1.5);
            int cy = floor + (int) ((h - floor) * t0);
            float halfW = far + (near - far) * (float) ((cy - floor) / (double) (h - floor));
            int dw = Math.round(halfW * 0.35f);
            int dh = Math.max(3, Math.round(dw * 0.35f));
            g.setColor(new Color(201, 165, 75, 60));
            g.drawPolygon(new int[] {Math.round(vx) - dw, Math.round(vx), Math.round(vx) + dw, Math.round(vx)},
                    new int[] {cy, cy - dh, cy, cy + dh}, 4);
        }
        // 벽에서 카펫으로 드리운 그림자 (벽과 바닥이 붙어 보이게)
        g.setPaint(new GradientPaint(0, floor, new Color(0, 0, 0, 120), 0, floor + h * 0.05f, new Color(0, 0, 0, 0)));
        g.fillRect(0, floor, w, (int) (h * 0.05) + 1);

        // ── 조명: 천장에서 작품과 경매사로 떨어지는 빛줄기
        beam(g, w * 0.60f, 0, w * 0.30f, w * 0.80f, h * 0.62f, 34);
        beam(g, w * 0.11f, 0, w * 0.01f, w * 0.23f, h * 0.70f, 30);
        spot(g, w * 0.60f, h * 0.05f, Math.max(w, h) * 0.50f, 60);
        spot(g, w * 0.11f, h * 0.30f, Math.max(w, h) * 0.22f, 45);

        // ── 관람석 앞 차단봉과 벨벳 줄 (가운데 통로는 열어 둠)
        int postTop = (int) (h * 0.665);
        int postBase = (int) (h * 0.735);
        float[] posts = {0.035f, 0.205f, 0.375f, 0.625f, 0.795f, 0.965f};
        for (int i = 0; i + 1 < posts.length; i++) {
            if (i == 2) {
                continue;
            }
            rope(g, (int) (w * posts[i]), (int) (w * posts[i + 1]), postTop + 5, (int) (h * 0.035));
        }
        for (float px : posts) {
            post(g, (int) (w * px), postTop, postBase);
        }

        // ── 위 휘장과 양옆 커튼
        curtain(g, 0, Math.max(30, (int) (w * 0.05)), h, false);
        curtain(g, w, Math.max(30, (int) (w * 0.05)), h, true);
        valance(g, w, Math.max(16, (int) (h * 0.045)));

        // 가장자리 어둡게
        g.setPaint(new RadialGradientPaint(new Point2D.Float(w / 2f, h * 0.45f), Math.max(w, h) * 0.72f,
                new float[] {0.55f, 1f}, new Color[] {new Color(0, 0, 0, 0), new Color(0, 0, 0, 130)}));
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

    /** 장면 바깥 바탕: 어두운 벽에 옅은 마름모 무늬 */
    static void paintBackdrop(Graphics2D g, int w, int h) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x22, 0x1A, 0x14), 0, h, Theme.WALL));
        g.fillRect(0, 0, w, h);
        java.awt.Composite saved = g.getComposite();
        g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.5f));
        lattice(g, 0, 0, w, h, 30);
        g.setComposite(saved);
    }

    private static void lattice(Graphics2D g, int x, int y, int w, int h, int step) {
        java.awt.Shape clip = g.getClip();
        g.clipRect(x, y, w, h);
        g.setColor(new Color(201, 165, 75, 20));
        for (int d = -h; d < w + h; d += step) {
            g.drawLine(x + d, y, x + d + h, y + h);
            g.drawLine(x + d, y + h, x + d + h, y);
        }
        g.setColor(new Color(201, 165, 75, 34));
        for (int yy = y; yy < y + h; yy += step) {
            for (int xx = x + ((yy - y) / step % 2 == 0 ? 0 : step / 2); xx < x + w; xx += step) {
                g.fillOval(xx - 1, yy + step / 2 - 1, 3, 3);
            }
        }
        g.setClip(clip);
    }

    private static void pilaster(Graphics2D g, int x, int top, int pw, int bottom) {
        g.setPaint(new GradientPaint(x, 0, new Color(0x2C, 0x21, 0x18), x + pw, 0, new Color(0x44, 0x34, 0x26)));
        g.fillRect(x, top, pw, bottom - top);
        g.setColor(new Color(0, 0, 0, 70));
        g.drawLine(x - 1, top, x - 1, bottom);
        g.setColor(new Color(201, 165, 75, 60));
        g.drawLine(x + pw / 2, top + 10, x + pw / 2, bottom - 10);
        // 기둥머리
        g.setColor(new Color(201, 165, 75, 90));
        g.fillRect(x - 3, bottom - 8, pw + 6, 4);
    }

    /** 천장에서 떨어지는 빛줄기 */
    private static void beam(Graphics2D g, float topX, float topY, float left, float right, float bottom, int alpha) {
        Polygon cone = new Polygon(
                new int[] {Math.round(topX - 10), Math.round(topX + 10), Math.round(right), Math.round(left)},
                new int[] {Math.round(topY), Math.round(topY), Math.round(bottom), Math.round(bottom)}, 4);
        g.setPaint(new GradientPaint(0, topY, new Color(255, 220, 160, alpha), 0, bottom, new Color(255, 220, 160, 0)));
        g.fillPolygon(cone);
    }

    private static void post(Graphics2D g, int x, int top, int base) {
        g.setColor(new Color(0, 0, 0, 90));
        g.fillOval(x - 12, base - 4, 24, 8);
        g.setPaint(new GradientPaint(x - 3, 0, new Color(0x8A, 0x6A, 0x2C), x + 3, 0, new Color(0xF0, 0xD4, 0x88)));
        g.fillRect(x - 2, top, 5, base - top);
        g.fillOval(x - 9, base - 5, 18, 7);
        g.fillOval(x - 5, top - 6, 10, 10);
    }

    private static void rope(Graphics2D g, int x1, int x2, int y, int sag) {
        java.awt.geom.QuadCurve2D curve = new java.awt.geom.QuadCurve2D.Float(x1, y, (x1 + x2) / 2f, y + sag * 2f, x2, y);
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x5C, 0x0C, 0x18));
        g.draw(curve);
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(new Color(0xC4, 0x3A, 0x4E));
        g.draw(new java.awt.geom.QuadCurve2D.Float(x1, y - 1, (x1 + x2) / 2f, y + sag * 2f - 1, x2, y - 1));
        g.setStroke(new BasicStroke(1f));
    }

    /** 양옆 커튼: 주름 진 붉은 벨벳, 금색 끈으로 묶음 */
    private static void curtain(Graphics2D g, int edge, int cw, int h, boolean right) {
        int dir = right ? -1 : 1;
        int tieY = (int) (h * 0.50);
        java.awt.geom.GeneralPath shape = new java.awt.geom.GeneralPath();
        shape.moveTo(edge, 0);
        shape.lineTo(edge + dir * cw * 1.3f, 0);
        shape.quadTo(edge + dir * cw * 1.25f, tieY * 0.6f, edge + dir * cw * 0.55f, tieY);
        shape.quadTo(edge + dir * cw * 0.9f, h * 0.75f, edge + dir * cw * 1.1f, h);
        shape.lineTo(edge, h);
        shape.closePath();
        g.setPaint(new GradientPaint(edge, 0, new Color(0x4A, 0x08, 0x14), edge + dir * cw * 0.32f, 0,
                new Color(0x8E, 0x1C, 0x2E), true));
        g.fill(shape);
        g.setPaint(new GradientPaint(edge, 0, new Color(0, 0, 0, 0), edge + dir * cw * 1.3f, 0, new Color(0, 0, 0, 90)));
        g.fill(shape);
        // 금색 끈과 술
        int tx = edge + dir * (int) (cw * 0.55f);
        g.setStroke(new BasicStroke(3f));
        g.setColor(Theme.GOLD);
        g.drawLine(edge, tieY, tx, tieY);
        g.setStroke(new BasicStroke(1f));
        g.fillOval(tx - 5, tieY - 5, 10, 10);
        g.setColor(Theme.GOLD_DIM);
        g.fillRect(tx - 3, tieY + 4, 6, 16);
    }

    /** 위 휘장: 물결 모양 붉은 벨벳과 금색 술 */
    private static void valance(Graphics2D g, int w, int vh) {
        int swags = Math.max(5, w / 140);
        float sw = w / (float) swags;
        java.awt.geom.GeneralPath shape = new java.awt.geom.GeneralPath();
        shape.moveTo(0, 0);
        shape.lineTo(w, 0);
        shape.lineTo(w, vh * 0.6f);
        for (int i = swags - 1; i >= 0; i--) {
            float x0 = i * sw;
            shape.quadTo(x0 + sw / 2, vh * 1.5f, x0, vh * 0.6f);
        }
        shape.closePath();
        g.setPaint(new GradientPaint(0, 0, new Color(0x5A, 0x0C, 0x18), 0, vh * 1.2f, new Color(0x92, 0x22, 0x34)));
        g.fill(shape);
        g.setStroke(new BasicStroke(2.5f));
        g.setColor(Theme.GOLD);
        java.awt.geom.GeneralPath fringe = new java.awt.geom.GeneralPath();
        fringe.moveTo(0, vh * 0.6f);
        for (int i = 0; i < swags; i++) {
            float x0 = i * sw;
            fringe.quadTo(x0 + sw / 2, vh * 1.5f, x0 + sw, vh * 0.6f);
        }
        g.draw(fringe);
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i <= swags; i++) {
            int x = Math.round(i * sw);
            g.fillOval(x - 4, Math.round(vh * 0.6f) - 2, 8, 8);
            g.fillRect(x - 1, Math.round(vh * 0.6f) + 4, 3, 8);
        }
    }

    private static void spot(Graphics2D g, float cx, float cy, float radius, int alpha) {
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), radius,
                new float[] {0f, 0.4f, 1f},
                new Color[] {new Color(255, 214, 150, alpha), new Color(255, 190, 120, alpha / 3), new Color(0, 0, 0, 0)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g.fillRect(0, 0, (int) (cx + radius), (int) (cy + radius));
    }
}
