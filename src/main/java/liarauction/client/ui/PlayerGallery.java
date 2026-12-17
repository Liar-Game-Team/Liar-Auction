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
import java.util.function.LongSupplier;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import liarauction.common.Avatar;
import liarauction.common.Protocol;

/** 현재 참가자와 공개된 낙찰 결과를 보여준다. */
final class PlayerGallery extends JPanel {

    private final Map<String, Integer> artworkCounts = new LinkedHashMap<>();
    /** 닉네임 → 캐릭터 (#75) */
    private final Map<String, Avatar> avatars = new java.util.HashMap<>();
    private final Set<Integer> settledRounds = new HashSet<>();
    /** 캐릭터 반응 (#99, #100): 낙찰·결투 승리는 기뻐하기, 유찰·결투 패배는 실망하기 */
    enum Mood { CALM, HAPPY, SAD }

    static final long REACTION = 2_600_000_000L;
    private final Map<String, Mood> moods = new java.util.HashMap<>();
    /** 팻말을 들고 있는 사람 (지금 최고 입찰자), 없으면 null */
    private String paddle;
    private final LongSupplier nanoTime;
    private long reactionStarted;
    private final Timer reactionTimer = new Timer(40, e -> tickReaction());
    private String myName;

    PlayerGallery() {
        this(System::nanoTime);
    }

    PlayerGallery(LongSupplier nanoTime) {
        super(new GridLayout(1, 0, 6, 0));
        this.nanoTime = nanoTime;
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
        calm();
        for (int i = 0; i < players.size(); i++) {
            artworkCounts.put(players.get(i), 0);
            avatars.put(players.get(i), i < characters.size() ? characters.get(i) : Avatar.defaultFor(i));
        }
        refresh();
    }

    /** 최고 입찰자가 팻말을 든다. 입찰이 취소되면 {@code NONE} */
    void topBidder(String nickname) {
        paddle = artworkCounts.containsKey(nickname) ? nickname : null;
        repaint();
    }

    /** 새 라운드: 팻말을 내리고 가만히 */
    void calm() {
        paddle = null;
        moods.clear();
        reactionTimer.stop();
        repaint();
    }

    /** 결투 결과. 구경하는 사람은 그대로 */
    void duelEnded(String winner, String attacker, String defender) {
        if (Protocol.NONE.equals(winner)) {
            return;
        }
        react(Map.of(winner, Mood.HAPPY, winner.equals(attacker) ? defender : attacker, Mood.SAD));
    }

    private void react(Map<String, Mood> reactions) {
        moods.clear();
        moods.putAll(reactions);
        reactionStarted = nanoTime.getAsLong();
        reactionTimer.restart();
        repaint();
    }

    void tickReaction() {
        if (nanoTime.getAsLong() - reactionStarted >= REACTION) {
            moods.clear();
            reactionTimer.stop();
        }
        repaint();
    }

    /** 지금 반응 (테스트용) */
    Mood moodOf(String nickname) {
        return moods.getOrDefault(nickname, Mood.CALM);
    }

    /** 팻말을 든 사람 (테스트용), 없으면 null */
    String paddleHolder() {
        return paddle;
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
        paddle = null;
        Map<String, Mood> reactions = new java.util.HashMap<>();
        if (Protocol.NONE.equals(winner)) {
            artworkCounts.keySet().forEach(name -> reactions.put(name, Mood.SAD));
        } else {
            reactions.put(winner, Mood.HAPPY);
        }
        react(reactions);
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
        if (nickname.equals(paddle)) {
            paddle = null;
        }
        refresh();
    }

    private void refresh() {
        removeAll();
        int index = 0;
        for (Map.Entry<String, Integer> entry : artworkCounts.entrySet()) {
            JPanel card = Theme.clear(new JPanel(new java.awt.BorderLayout()));
            card.add(new AnimalSeat(entry.getKey(), avatars.getOrDefault(entry.getKey(), Avatar.defaultFor(index))),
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

    /** 경매사와 작품을 바라보는 뒷모습 (#75, #76) */
    final class AnimalSeat extends JPanel {
        private final String nickname;
        private final Avatar avatar;

        AnimalSeat(String nickname, Avatar avatar) {
            this.nickname = nickname;
            this.avatar = avatar;
            setOpaque(false);
            setPreferredSize(new Dimension(80, 72));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            int size = Math.min(getWidth(), getHeight());
            int x = (getWidth() - size) / 2;
            int y = getHeight() - size;
            Graphics2D g = (Graphics2D) graphics;
            Mood mood = moodOf(nickname);
            double t = (nanoTime.getAsLong() - reactionStarted) / 1e9;
            if (mood == Mood.HAPPY) {
                // 두 팔을 들고 폴짝폴짝
                int jump = (int) (size * 0.13 * Math.abs(Math.sin(t * Math.PI * 2.2)));
                AnimalPainter.paintCheer(g, avatar, x, y - jump, size, t);
            } else if (mood == Mood.SAD) {
                AnimalPainter.paintSad(g, avatar, x, y, size, t);
            } else {
                AnimalPainter.paint(g, avatar, true, x, y, size);
            }
            if (nickname.equals(paddle)) {
                AnimalPainter.paintPaddle(g, avatar, x, y, size);
            }
        }
    }
}
