package liarauction.client.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import javax.swing.Icon;
import liarauction.common.Avatar;

/**
 * 참가자 동물 캐릭터 그리기 (#75). 100×100 좌표로 그리고 크기에 맞춰 늘린다.
 * <ul>
 *   <li>앞모습: 대기실 미리보기·참가자 목록 (얼굴이 보임)</li>
 *   <li>뒷모습: 게임 화면 자리 (경매사와 작품을 바라보는 모습)</li>
 * </ul>
 * 동물마다 귀 모양이 다르고, 털 색은 {@link #FUR} 중 하나. 더 예쁜 그림은 #74(파트 A)에서.
 */
final class AnimalPainter {

    /** 털 색 ({@link Avatar#COLORS}개) */
    static final Color[] FUR = {
        new Color(0xBE, 0x92, 0x69), new Color(0xD4, 0xC2, 0xA0),
        new Color(0x98, 0x89, 0x82), new Color(0xB6, 0x80, 0x57),
        new Color(0xDF, 0xD4, 0xBF), new Color(0x78, 0x6E, 0x65)
    };
    /** 색 이름 (고르는 화면) */
    static final String[] FUR_NAMES = {"갈색", "베이지", "회색", "주황 갈색", "크림", "진회색"};

    private static final Color SUIT = new Color(0x28, 0x2E, 0x39);
    private static final Color INK = new Color(0x2A, 0x1F, 0x18);
    private static final Color MUZZLE = new Color(0xF2, 0xE8, 0xD8);

    private AnimalPainter() {
    }

    /** (x, y)에 size×size 크기로 그린다 */
    static void paint(Graphics2D g0, Avatar avatar, boolean back, int x, int y, int size) {
        Graphics2D g = (Graphics2D) g0.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.translate(x, y);
            g.scale(size / 100.0, size / 100.0);
            Color fur = FUR[avatar.color() % FUR.length];
            if (back) {
                paintBack(g, avatar.species(), fur);
            } else {
                paintFront(g, avatar.species(), fur);
            }
        } finally {
            g.dispose();
        }
    }

    /** 기뻐하는 뒷모습 (#100): 두 팔을 들고 금빛 반짝이. t는 시작한 뒤 지난 초 */
    static void paintCheer(Graphics2D g0, Avatar avatar, int x, int y, int size, double t) {
        Graphics2D g = scaled(g0, x, y, size);
        try {
            Color fur = FUR[avatar.color() % FUR.length];
            arm(g, fur, 27, 66, 12, 34);
            arm(g, fur, 73, 66, 88, 34);
            paintBack(g, avatar.species(), fur);
            g.setColor(Theme.GOLD_LIGHT);
            for (int i = 0; i < 6; i++) {
                double phase = (t * 1.4 + i / 6.0) % 1;
                int sx = (int) (50 + Math.cos(i * 1.9) * (26 + 22 * phase));
                int sy = (int) (30 - 24 * phase + (i % 2) * 12);
                int r = (int) Math.round(4 * (1 - phase)) + 1;
                g.fillPolygon(new int[] {sx, sx + r, sx, sx - r}, new int[] {sy - 2 * r, sy, sy + 2 * r, sy}, 4);
            }
        } finally {
            g.dispose();
        }
    }

    /** 실망한 뒷모습 (#100): 몸이 내려앉고 땀방울 */
    static void paintSad(Graphics2D g0, Avatar avatar, int x, int y, int size, double t) {
        double sink = Math.min(1, t / 0.35);
        Graphics2D g = scaled(g0, x, y, size);
        try {
            g.translate(50, 100);
            g.scale(1 + 0.03 * sink, 1 - 0.14 * sink);
            g.translate(-50, -100);
            paintBack(g, avatar.species(), FUR[avatar.color() % FUR.length]);
            int drop = (int) (8 * ((t * 0.8) % 1));
            g.setColor(new Color(0x7F, 0xC4, 0xEE));
            g.fillOval(73, 26 + drop, 8, 9);
            g.fillPolygon(new int[] {73, 77, 81}, new int[] {30 + drop, 19 + drop, 30 + drop}, 3);
        } finally {
            g.dispose();
        }
    }

    /** 입찰 팻말 (#99): 오른손에 들고 있는 금테 원판 */
    static void paintPaddle(Graphics2D g0, Avatar avatar, int x, int y, int size) {
        Graphics2D g = scaled(g0, x, y, size);
        try {
            g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(0x7A, 0x4E, 0x2C));
            g.drawLine(86, 54, 86, 24);
            arm(g, FUR[avatar.color() % FUR.length], 73, 68, 86, 48);
            g.setColor(Theme.GOLD);
            g.fillOval(71, 0, 30, 30);
            g.setColor(new Color(0xF8, 0xF0, 0xDC));
            g.fillOval(74, 3, 24, 24);
            g.setColor(new Color(0xB0, 0x24, 0x2C));
            g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawPolyline(new int[] {80, 86, 92}, new int[] {16, 9, 16}, 3);
            g.drawLine(86, 10, 86, 21);
        } finally {
            g.dispose();
        }
    }

    private static void arm(Graphics2D g, Color fur, int x1, int y1, int x2, int y2) {
        g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(SUIT);
        g.drawLine(x1, y1, x2, y2);
        g.setColor(fur);
        g.fillOval(x2 - 6, y2 - 9, 12, 12);
    }

    private static Graphics2D scaled(Graphics2D g0, int x, int y, int size) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(x, y);
        g.scale(size / 100.0, size / 100.0);
        return g;
    }

    private static void paintFront(Graphics2D g, Avatar.Species species, Color fur) {
        // 몸 (정장) + 나비넥타이
        g.setColor(SUIT);
        g.fillRoundRect(24, 62, 52, 40, 22, 22);
        g.setColor(new Color(0xF4, 0xEF, 0xE6));
        g.fillPolygon(new int[] {42, 50, 58}, new int[] {62, 80, 62}, 3);
        g.setColor(Theme.GOLD);
        g.fillPolygon(new int[] {44, 50, 44}, new int[] {64, 67, 70}, 3);
        g.fillPolygon(new int[] {56, 50, 56}, new int[] {64, 67, 70}, 3);

        paintEars(g, species, fur, false);
        g.setColor(fur);
        g.fillOval(29, 24, 42, 40);
        if (species == Avatar.Species.FOX) {
            // 여우: 볼과 턱이 하얗고 얼굴이 뾰족
            g.setColor(MUZZLE);
            g.fillPolygon(new int[] {31, 50, 69, 60, 40}, new int[] {46, 66, 46, 58, 58}, 5);
        } else {
            g.setColor(MUZZLE);
            g.fillOval(41, 44, 18, 14);
        }
        // 눈, 코
        g.setColor(INK);
        g.fillOval(40, 38, 5, 6);
        g.fillOval(55, 38, 5, 6);
        g.fillOval(47, 46, 6, 4);
        g.setStroke(new BasicStroke(1.2f));
        g.drawLine(50, 50, 50, 53);
        g.drawArc(45, 50, 5, 4, 180, 180);
        g.drawArc(50, 50, 5, 4, 180, 180);
        if (species == Avatar.Species.CAT) {
            g.setColor(new Color(0x5A, 0x4A, 0x3E));
            g.drawLine(36, 49, 25, 47);
            g.drawLine(36, 52, 25, 53);
            g.drawLine(64, 49, 75, 47);
            g.drawLine(64, 52, 75, 53);
        }
        if (species == Avatar.Species.RABBIT || species == Avatar.Species.BEAR) {
            g.setColor(new Color(0xE8, 0x9A, 0x8C, 150));
            g.fillOval(33, 47, 7, 4);
            g.fillOval(60, 47, 7, 4);
        }
    }

    private static void paintBack(Graphics2D g, Avatar.Species species, Color fur) {
        // 바닥 그림자
        g.setColor(new Color(0, 0, 0, 70));
        g.fillOval(18, 88, 64, 12);
        // 어깨 (정장 뒤판, 가운데 솔기)
        g.setColor(SUIT);
        g.fillRoundRect(20, 56, 60, 40, 30, 30);
        g.setColor(new Color(0x1C, 0x21, 0x2A));
        g.drawLine(50, 62, 50, 94);
        paintEars(g, species, fur, true);
        // 뒤통수
        g.setColor(fur);
        g.fillOval(30, 22, 40, 40);
        g.setColor(new Color(0, 0, 0, 35));
        g.fillOval(36, 46, 28, 14);
    }

    /** 귀: 동물마다 모양이 다르다 */
    private static void paintEars(Graphics2D g, Avatar.Species species, Color fur, boolean back) {
        Color inner = back ? fur.darker() : new Color(0xE8, 0xAA, 0x9C);
        switch (species) {
            case BEAR -> {
                g.setColor(fur);
                g.fillOval(26, 18, 18, 18);
                g.fillOval(56, 18, 18, 18);
                g.setColor(inner);
                g.fillOval(31, 23, 8, 8);
                g.fillOval(61, 23, 8, 8);
            }
            case CAT -> {
                g.setColor(fur);
                g.fillPolygon(new Polygon(new int[] {30, 33, 47}, new int[] {38, 12, 27}, 3));
                g.fillPolygon(new Polygon(new int[] {70, 67, 53}, new int[] {38, 12, 27}, 3));
                g.setColor(inner);
                g.fillPolygon(new Polygon(new int[] {34, 35, 43}, new int[] {32, 19, 28}, 3));
                g.fillPolygon(new Polygon(new int[] {66, 65, 57}, new int[] {32, 19, 28}, 3));
            }
            case FOX -> {
                g.setColor(fur);
                g.fillPolygon(new Polygon(new int[] {28, 30, 49}, new int[] {40, 4, 26}, 3));
                g.fillPolygon(new Polygon(new int[] {72, 70, 51}, new int[] {40, 4, 26}, 3));
                g.setColor(back ? fur.darker() : INK);
                g.fillPolygon(new Polygon(new int[] {29, 30, 36}, new int[] {16, 4, 10}, 3));
                g.fillPolygon(new Polygon(new int[] {71, 70, 64}, new int[] {16, 4, 10}, 3));
            }
            case RABBIT -> {
                g.setColor(fur);
                g.fillOval(33, -6, 13, 40);
                g.fillOval(54, -6, 13, 40);
                g.setColor(inner);
                g.fillOval(37, 0, 5, 28);
                g.fillOval(58, 0, 5, 28);
            }
            case DOG -> {
                // 늘어진 귀 (머리 옆으로)
                g.setColor(fur.darker());
                g.fillOval(22, 26, 16, 32);
                g.fillOval(62, 26, 16, 32);
            }
            default -> throw new IllegalArgumentException("모르는 동물: " + species);
        }
    }

    /** 목록 칸 등에 쓰는 작은 앞모습 아이콘 */
    static Icon icon(Avatar avatar, int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                paint((Graphics2D) g, avatar, false, x, y, size);
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }
}
