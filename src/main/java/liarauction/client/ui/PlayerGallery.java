package liarauction.client.ui;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import liarauction.common.Avatar;
import liarauction.common.Protocol;

/** 현재 참가자와 공개된 낙찰 결과를 보여준다. */
final class PlayerGallery extends JPanel {

    private final Map<String, Integer> artworkCounts = new LinkedHashMap<>();
    /** 닉네임 → 캐릭터 (#75) */
    private final Map<String, Avatar> avatars = new java.util.HashMap<>();
    private final Set<Integer> settledRounds = new HashSet<>();
    private String myName;

    PlayerGallery() {
        super(new GridLayout(1, 0, 6, 0));
        Theme.clear(this);
    }

    void startGame(String myName, List<String> players) {
        startGame(myName, players, List.of());
    }

    /** characters는 players와 같은 순서 (모자라면 기본 캐릭터) */
    void startGame(String myName, List<String> players, List<Avatar> characters) {
        this.myName = myName;
        artworkCounts.clear();
        settledRounds.clear();
        avatars.clear();
        for (int i = 0; i < players.size(); i++) {
            artworkCounts.put(players.get(i), 0);
            avatars.put(players.get(i), i < characters.size() ? characters.get(i) : Avatar.defaultFor(i));
        }
        refresh();
    }

    /** 캐릭터 (테스트용) */
    Avatar avatarOf(String nickname) {
        return avatars.get(nickname);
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

    /** 결투로 작품 한 점이 넘어갔을 때 (#50) */
    void artworkMoved(String from, String to) {
        if (artworkCounts.containsKey(from)) {
            artworkCounts.put(from, Math.max(0, artworkCounts.get(from) - 1));
        }
        if (artworkCounts.containsKey(to)) {
            artworkCounts.put(to, artworkCounts.get(to) + 1);
        }
        refresh();
    }

    /** 작품 수 (테스트용) */
    int artworkCount(String nickname) {
        return artworkCounts.getOrDefault(nickname, 0);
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
            card.add(new AnimalSeat(avatars.getOrDefault(entry.getKey(), Avatar.defaultFor(index))),
                    java.awt.BorderLayout.CENTER);
            index++;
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

    /** 경매사와 작품을 바라보고 앉은 뒷모습 (#75, #76) */
    private static final class AnimalSeat extends JPanel {
        private final Avatar avatar;

        AnimalSeat(Avatar avatar) {
            this.avatar = avatar;
            setOpaque(false);
            setPreferredSize(new Dimension(80, 72));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            int size = Math.min(getWidth(), getHeight());
            AnimalPainter.paint((Graphics2D) graphics, avatar, true, (getWidth() - size) / 2, getHeight() - size, size);
        }
    }
}
