package liarauction.client.ui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import liarauction.common.GameConfig;
import liarauction.common.Phase;

/** 상단 상태 표시: 라운드, 단계, 남은 시간, 내 현금, 함께하는 사람 (다른 사람 현금은 비공개) */
public final class StatusPanel extends JPanel {

    private final JLabel roundLabel = new JLabel();
    private final JLabel phaseLabel = new JLabel();
    private final JLabel timeLabel = new JLabel();
    private final JLabel cashLabel = new JLabel();
    /** 함께하는 사람: 자리가 모자라면 이것부터 줄인다 (#95) */
    private final JLabel othersLabel = new JLabel();

    /** 입장 순서대로 닉네임 → 현금 */
    private final Map<String, Integer> cash = new LinkedHashMap<>();
    private String myName = "";
    private int totalRounds;
    private int secondsLeft;
    private final Timer countdown = new Timer(1000, e -> tick());

    public StatusPanel() {
        super(new RowLayout());
        Theme.card(this, null);
        roundLabel.setFont(Theme.TITLE.deriveFont(20f));
        roundLabel.setForeground(Theme.GOLD);
        phaseLabel.setFont(Theme.BOLD.deriveFont(16f));
        phaseLabel.setForeground(Theme.TEXT);
        timeLabel.setFont(Theme.NUMBER.deriveFont(18f));
        timeLabel.setForeground(Theme.GOLD_LIGHT);
        cashLabel.setForeground(Theme.TEXT_DIM);
        add(roundLabel);
        add(phaseLabel);
        add(timeLabel);
        add(cashLabel);
        othersLabel.setForeground(Theme.TEXT_DIM);
        add(othersLabel);
    }

    /** 소리 켜기·끄기 (#98): 줄 맨 오른쪽 */
    void addSoundButton(Sounds sounds) {
        JButton button = new JButton(ItemIcons.SOUND_ON);
        button.setPreferredSize(new Dimension(40, 28));
        button.setToolTipText("소리 끄기");
        button.addActionListener(e -> {
            sounds.setMuted(!sounds.isMuted());
            button.setIcon(sounds.isMuted() ? ItemIcons.SOUND_OFF : ItemIcons.SOUND_ON);
            button.setToolTipText(sounds.isMuted() ? "소리 켜기" : "소리 끄기");
        });
        add(button);
    }

    public void startGame(String myName, List<String> players, int startCash, int totalRounds) {
        this.myName = myName;
        this.totalRounds = totalRounds;
        cash.clear();
        for (String name : players) {
            cash.put(name, startCash);
        }
        setRound(0);
        setPhase(Phase.WAITING, 0);
        updateCash();
    }

    public void setRound(int round) {
        roundLabel.setText("라운드 " + round + " / " + totalRounds);
    }

    /** 서버 PHASE 메시지 기준으로 남은 시간을 다시 맞춘다. */
    public void setPhase(Phase phase, int seconds) {
        phaseLabel.setText("단계: " + phase.label());
        secondsLeft = seconds;
        updateTime();
        if (seconds > 0) {
            countdown.restart();
        } else {
            countdown.stop();
        }
    }

    public void setCash(String nickname, int amount) {
        if (cash.containsKey(nickname)) {
            cash.put(nickname, amount);
            updateCash();
        }
    }

    /** 게임 중 나간 플레이어는 목록에서 뺀다 */
    public void removePlayer(String nickname) {
        cash.remove(nickname);
        updateCash();
    }

    public void stop() {
        countdown.stop();
    }

    private void updateCash() {
        StringBuilder sb = new StringBuilder("내 현금 ");
        Integer mine = cash.get(myName);
        sb.append(mine == null ? "-" : GameConfig.money(mine));
        StringBuilder others = new StringBuilder();
        for (String name : cash.keySet()) {
            if (!name.equals(myName)) {
                others.append(others.length() == 0 ? "" : ", ").append(name);
            }
        }
        cashLabel.setText(sb.toString());
        othersLabel.setText(others.length() == 0 ? "" : "·   함께하는 사람: " + others);
    }

    /**
     * 한 줄로 놓는다. 창이 좁으면 간격을 줄이고, 그래도 모자라면 마지막 칸(함께하는 사람)만
     * 말줄임표로 줄인다. 다음 줄로 밀려 내 현금이 잘리지 않게 (#95).
     */
    private static final class RowLayout implements LayoutManager {
        private static final int GAP = 22;
        private static final int NARROW_GAP = 12;
        private static final int PAD = 6;

        @Override
        public void layoutContainer(Container parent) {
            Insets in = parent.getInsets();
            int right = parent.getWidth() - in.right;
            int gap = preferredLayoutSize(parent).width <= parent.getWidth() ? GAP : NARROW_GAP;
            int x = in.left + gap;
            int height = parent.getHeight() - in.top - in.bottom;
            for (Component c : parent.getComponents()) {
                if (c instanceof JButton) {
                    // 소리 버튼은 오른쪽 끝에 먼저 자리를 준다
                    Dimension d = c.getPreferredSize();
                    c.setBounds(right - d.width - 4, in.top + (height - d.height) / 2, d.width, d.height);
                    right -= d.width + 4 + NARROW_GAP;
                }
            }
            for (Component c : parent.getComponents()) {
                if (c instanceof JButton) {
                    continue;
                }
                int w = Math.max(0, Math.min(c.getPreferredSize().width, right - x));
                c.setBounds(x, in.top, w, height);
                x += w + gap;
            }
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets in = parent.getInsets();
            int w = GAP;
            int h = 0;
            for (Component c : parent.getComponents()) {
                Dimension d = c.getPreferredSize();
                w += d.width + GAP;
                h = Math.max(h, d.height);
            }
            return new Dimension(w + in.left + in.right, h + 2 * PAD + in.top + in.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(0, preferredLayoutSize(parent).height);
        }

        @Override
        public void addLayoutComponent(String name, Component comp) {
        }

        @Override
        public void removeLayoutComponent(Component comp) {
        }
    }

    private void tick() {
        if (secondsLeft > 0) {
            secondsLeft--;
        }
        updateTime();
        if (secondsLeft == 0) {
            countdown.stop();
        }
    }

    private void updateTime() {
        timeLabel.setText("남은 시간: " + secondsLeft + "초");
    }
}
