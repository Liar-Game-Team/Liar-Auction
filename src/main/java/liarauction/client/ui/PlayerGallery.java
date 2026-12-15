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
    private final Map<String, Integer> characterStyles = new LinkedHashMap<>();
    private final Set<Integer> settledRounds = new HashSet<>();
    private String myName;

    PlayerGallery() {
        super(new GridLayout(1, 0, 6, 0));
        Theme.clear(this);
    }

    void startGame(String myName, List<String> players) {
        this.myName = myName;
        artworkCounts.clear();
        characterStyles.clear();
        settledRounds.clear();
        int style = 0;
        for (String name : players) {
            artworkCounts.put(name, 0);
            characterStyles.put(name, style++);
        }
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
        characterStyles.remove(nickname);
        refresh();
    }

    private void refresh() {
        removeAll();
        for (Map.Entry<String, Integer> entry : artworkCounts.entrySet()) {
            JPanel card = Theme.clear(new JPanel(new java.awt.BorderLayout()));
            card.add(new AnimalSeat(characterStyles.get(entry.getKey())), java.awt.BorderLayout.CENTER);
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

    static final class AnimalSeat extends JPanel {
        private final Animal animal;

        AnimalSeat(int index) {
            Animal[] animals = Animal.values();
            animal = animals[Math.floorMod(index, animals.length)];
            setOpaque(false);
            setPreferredSize(new Dimension(80, 96));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                double scale = Math.min(getWidth() / 80.0, getHeight() / 96.0);
                if (scale <= 0) {
                    return;
                }
                g.translate((getWidth() - 80 * scale) / 2, (getHeight() - 96 * scale) / 2);
                g.scale(scale, scale);
                int x = 40;
                int y = 7;

                g.setColor(Theme.GOLD_DIM);
                g.fillRoundRect(x - 28, y + 46, 56, 35, 10, 10);
                g.setColor(Theme.CARPET);
                g.fillRoundRect(x - 24, y + 49, 48, 28, 8, 8);
                drawTail(g, x, y);
                drawEars(g, x, y);

                g.setColor(animal.fur);
                g.fillOval(x - 18, y + 13, 36, 32);
                g.setColor(animal.highlight);
                g.drawArc(x - 12, y + 18, 24, 21, 200, 140);

                g.setColor(new Color(0x28, 0x2E, 0x39));
                g.fillRoundRect(x - 24, y + 42, 48, 40, 16, 16);
                g.setColor(Theme.GOLD_LIGHT);
                g.fillPolygon(new int[] {x - 11, x, x + 11}, new int[] {y + 43, y + 53, y + 43}, 3);
                g.setColor(Theme.GOLD);
                g.fillRoundRect(x - 2, y + 51, 4, 26, 2, 2);
            } finally {
                g.dispose();
            }
        }

        private void drawEars(Graphics2D g, int x, int y) {
            g.setColor(animal.fur);
            switch (animal) {
                case DOG -> {
                    g.fillOval(x - 21, y + 18, 12, 21);
                    g.fillOval(x + 9, y + 18, 12, 21);
                }
                case CAT -> {
                    triangle(g, x - 18, y + 21, x - 15, y + 2, x - 3, y + 16);
                    triangle(g, x + 18, y + 21, x + 15, y + 2, x + 3, y + 16);
                    g.setColor(animal.innerEar);
                    triangle(g, x - 14, y + 15, x - 13, y + 7, x - 8, y + 14);
                    triangle(g, x + 14, y + 15, x + 13, y + 7, x + 8, y + 14);
                }
                case FOX, WOLF -> {
                    triangle(g, x - 18, y + 24, x - 14, y - 2, x - 2, y + 16);
                    triangle(g, x + 18, y + 24, x + 14, y - 2, x + 2, y + 16);
                    g.setColor(animal.innerEar);
                    triangle(g, x - 14, y + 15, x - 13, y + 4, x - 8, y + 13);
                    triangle(g, x + 14, y + 15, x + 13, y + 4, x + 8, y + 13);
                }
                case RABBIT -> {
                    g.fillRoundRect(x - 15, y - 7, 10, 27, 8, 8);
                    g.fillRoundRect(x + 5, y - 7, 10, 27, 8, 8);
                    g.setColor(animal.innerEar);
                    g.fillRoundRect(x - 12, y - 3, 4, 18, 4, 4);
                    g.fillRoundRect(x + 8, y - 3, 4, 18, 4, 4);
                }
                case BEAR -> {
                    g.fillOval(x - 21, y + 8, 16, 16);
                    g.fillOval(x + 5, y + 8, 16, 16);
                    g.setColor(animal.innerEar);
                    g.fillOval(x - 17, y + 12, 8, 8);
                    g.fillOval(x + 9, y + 12, 8, 8);
                }
            }
        }

        private void drawTail(Graphics2D g, int x, int y) {
            g.setColor(animal.fur);
            switch (animal) {
                case DOG -> g.fillOval(x + 17, y + 57, 14, 11);
                case CAT -> {
                    g.setStroke(new java.awt.BasicStroke(5, java.awt.BasicStroke.CAP_ROUND,
                            java.awt.BasicStroke.JOIN_ROUND));
                    g.drawArc(x + 13, y + 53, 24, 24, 275, 235);
                }
                case FOX -> g.fillOval(x + 15, y + 53, 18, 25);
                case RABBIT -> g.fillOval(x + 17, y + 61, 11, 11);
                case BEAR -> g.fillOval(x + 18, y + 59, 10, 10);
                case WOLF -> g.fillOval(x + 15, y + 58, 16, 14);
            }
        }

        private static void triangle(Graphics2D g, int x1, int y1, int x2, int y2, int x3, int y3) {
            g.fillPolygon(new int[] {x1, x2, x3}, new int[] {y1, y2, y3}, 3);
        }
    }

    private enum Animal {
        DOG(new Color(0xBE, 0x92, 0x69), new Color(0x8B, 0x5C, 0x3B), new Color(0xE2, 0xBD, 0x98)),
        CAT(new Color(0x86, 0x9A, 0xAD), new Color(0xB9, 0x80, 0x83), new Color(0xB7, 0xC4, 0xCE)),
        FOX(new Color(0xD5, 0x78, 0x36), new Color(0xF2, 0xD1, 0xAA), new Color(0xED, 0xA4, 0x65)),
        RABBIT(new Color(0xE4, 0xD6, 0xC5), new Color(0xCC, 0x94, 0x91), new Color(0xF3, 0xE9, 0xDD)),
        BEAR(new Color(0x70, 0x55, 0x46), new Color(0xB3, 0x8C, 0x77), new Color(0xA2, 0x83, 0x6D)),
        WOLF(new Color(0xA2, 0xA9, 0xAD), new Color(0x73, 0x7E, 0x85), new Color(0xD1, 0xD5, 0xD7));

        private final Color fur;
        private final Color innerEar;
        private final Color highlight;

        Animal(Color fur, Color innerEar, Color highlight) {
            this.fur = fur;
            this.innerEar = innerEar;
            this.highlight = highlight;
        }
    }
}
