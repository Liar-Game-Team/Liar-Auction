package liarauction.client.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import liarauction.common.Protocol;

/** 현재 참가자와 공개된 낙찰 결과를 보여준다. */
final class PlayerGallery extends JPanel {

    private final Map<String, Integer> artworkCounts = new LinkedHashMap<>();
    private final Set<Integer> settledRounds = new HashSet<>();
    private String myName;

    PlayerGallery() {
        super(new GridLayout(1, 0, 6, 0));
        Theme.clear(this);
    }

    void startGame(String myName, List<String> players) {
        this.myName = myName;
        artworkCounts.clear();
        settledRounds.clear();
        players.forEach(name -> artworkCounts.put(name, 0));
        refresh();
    }

    void roundEnded(int round, String winner) {
        if (round < 1 || !settledRounds.add(round)) {
            return;
        }
        if (!Protocol.NONE.equals(winner) && artworkCounts.containsKey(winner)) {
            artworkCounts.put(winner, artworkCounts.get(winner) + 1);
        }
        refresh();
    }

    void removePlayer(String nickname) {
        artworkCounts.remove(nickname);
        refresh();
    }

    private void refresh() {
        removeAll();
        int index = 0;
        for (Map.Entry<String, Integer> entry : artworkCounts.entrySet()) {
            JPanel card = Theme.clear(new JPanel(new java.awt.BorderLayout()));
            card.add(new AnimalSeat(index++), java.awt.BorderLayout.CENTER);
            String name = entry.getKey() + (entry.getKey().equals(myName) ? " (나)" : "");
            JLabel label = new JLabel(name + " · 작품 " + entry.getValue() + "점", SwingConstants.CENTER);
            label.setFont(Theme.SMALL);
            label.setForeground(Theme.TEXT);
            card.add(label, java.awt.BorderLayout.SOUTH);
            add(card);
        }
        revalidate();
        repaint();
    }

    private static final class AnimalSeat extends JPanel {
        private static final Color[] FUR = {
            new Color(0xBE, 0x92, 0x69), new Color(0xD4, 0xC2, 0xA0),
            new Color(0x98, 0x89, 0x82), new Color(0xB6, 0x80, 0x57),
            new Color(0xDF, 0xD4, 0xBF), new Color(0x78, 0x6E, 0x65)
        };
        private final Color fur;

        AnimalSeat(int index) {
            fur = FUR[index % FUR.length];
            setOpaque(false);
            setPreferredSize(new Dimension(80, 72));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int x = getWidth() / 2;
                int y = Math.max(0, (getHeight() - 70) / 2);
                g.setColor(Theme.GOLD_DIM);
                g.fillRoundRect(x - 28, y + 34, 56, 35, 10, 10);
                g.setColor(Theme.CARPET);
                g.fillRoundRect(x - 24, y + 37, 48, 29, 8, 8);
                g.setColor(fur);
                g.fillOval(x - 19, y + 4, 13, 22);
                g.fillOval(x + 6, y + 4, 13, 22);
                g.fillOval(x - 17, y + 4, 34, 31);
                g.setColor(new Color(0x28, 0x2E, 0x39));
                g.fillRoundRect(x - 21, y + 30, 42, 34, 16, 16);
                g.setColor(Theme.GOLD_LIGHT);
                g.fillRect(x - 2, y + 33, 4, 22);
            } finally {
                g.dispose();
            }
        }
    }
}
