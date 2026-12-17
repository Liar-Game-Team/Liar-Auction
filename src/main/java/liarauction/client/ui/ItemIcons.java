package liarauction.client.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;

/** 아이템 함의 작은 그림 (#13). 22×22 */
final class ItemIcons {

    static final int SIZE = 22;

    /** 감정서: 돌돌 말린 두루마리와 붉은 도장 */
    static final Icon CERTIFICATE = icon(g -> {
        g.setColor(new Color(0xF1, 0xE3, 0xC2));
        g.fillRect(4, 4, 14, 14);
        g.setColor(new Color(0x8A, 0x58, 0x34));
        g.fillRoundRect(2, 2, 18, 4, 4, 4);
        g.fillRoundRect(2, 16, 18, 4, 4, 4);
        g.setColor(new Color(0x3A, 0x2A, 0x1C));
        g.drawLine(6, 9, 15, 9);
        g.drawLine(6, 12, 12, 12);
        g.setColor(new Color(0x8E, 0x1F, 0x2B));
        g.fillOval(13, 11, 5, 5);
    });

    /** 교란: 엇갈린 말풍선 */
    static final Icon JAMMER = icon(g -> {
        g.setColor(Theme.TEXT_DIM);
        g.fillRoundRect(1, 3, 13, 10, 6, 6);
        g.fillPolygon(new int[] {4, 8, 3}, new int[] {12, 12, 17}, 3);
        g.setColor(Theme.GOLD);
        g.fillRoundRect(8, 8, 13, 10, 6, 6);
        g.fillPolygon(new int[] {17, 13, 19}, new int[] {17, 17, 21}, 3);
        g.setColor(Theme.WALL);
        g.setStroke(new BasicStroke(1.6f));
        g.drawLine(12, 11, 17, 15);
        g.drawLine(17, 11, 12, 15);
    });

    /** 뺏기: 엇갈린 두 칼 (결투) */
    static final Icon STEAL = icon(g -> {
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xD8, 0xD8, 0xDC));
        g.drawLine(4, 4, 17, 17);
        g.drawLine(18, 4, 5, 17);
        g.setColor(Theme.GOLD);
        g.drawLine(13, 18, 19, 12);
        g.drawLine(3, 12, 9, 18);
        g.setColor(Theme.BAD);
        g.fillOval(17, 16, 4, 4);
        g.fillOval(1, 16, 4, 4);
    });

    /** 소리 켜짐 (#98) */
    static final Icon SOUND_ON = icon(g -> {
        speaker(g);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawArc(9, 7, 7, 8, -60, 120);
        g.drawArc(8, 3, 12, 16, -60, 120);
    });

    /** 소리 꺼짐 (#98) */
    static final Icon SOUND_OFF = icon(g -> {
        speaker(g);
        g.setColor(Theme.BAD);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(14, 8, 20, 14);
        g.drawLine(20, 8, 14, 14);
    });

    private static void speaker(Graphics2D g) {
        g.setColor(Theme.GOLD);
        g.fillRect(2, 8, 4, 6);
        g.fillPolygon(new int[] {5, 11, 11, 5}, new int[] {8, 3, 19, 14}, 4);
    }

    private ItemIcons() {
    }

    /** 그리는 방법 → 아이콘 */
    static Icon icon(java.util.function.Consumer<Graphics2D> painter) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.translate(x, y);
                    painter.accept(g);
                } finally {
                    g.dispose();
                }
            }

            @Override
            public int getIconWidth() {
                return SIZE;
            }

            @Override
            public int getIconHeight() {
                return SIZE;
            }
        };
    }
}
