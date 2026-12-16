package liarauction.client.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import liarauction.common.Message;
import liarauction.common.Protocol;

/**
 * 결투 창 (#50). 뺏기 결투가 시작되면 경매장 위에 작게 뜬다.
 * 결투하는 두 사람은 보기를 고르고, 나머지는 관전한다. 결과가 나오면 몇 초 뒤 닫힌다.
 */
public final class DuelWindow extends JPanel {

    static final Dimension SIZE = new Dimension(440, 290);
    /** 결과를 보여 주는 시간 (ms) */
    static final int RESULT_MS = 4500;

    private final Consumer<Message> sender;
    private final JLabel titleLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel subLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel questionLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel statusLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JPanel choicePanel = Theme.clear(new JPanel(new GridLayout(0, 2, 8, 6)));
    private final List<JButton> choiceButtons = new ArrayList<>();
    private final Timer countdown;
    private final Timer closer;
    private String myName = "";
    private int duelId = -1;
    private boolean mine;
    private int secondsLeft;
    private boolean finished;

    public DuelWindow(Consumer<Message> sender) {
        super(new BorderLayout(0, 8));
        this.sender = sender;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        setPreferredSize(SIZE);

        titleLabel.setFont(Theme.TITLE.deriveFont(19f));
        titleLabel.setForeground(Theme.GOLD_LIGHT);
        subLabel.setFont(Theme.SMALL);
        subLabel.setForeground(Theme.TEXT_DIM);
        questionLabel.setFont(Theme.BOLD.deriveFont(18f));
        questionLabel.setForeground(Theme.TEXT);
        statusLabel.setFont(Theme.BODY);
        statusLabel.setForeground(Theme.TEXT_DIM);

        JPanel top = Theme.clear(new JPanel(new GridLayout(0, 1, 0, 2)));
        top.add(titleLabel);
        top.add(subLabel);
        top.add(questionLabel);
        add(top, BorderLayout.NORTH);
        add(choicePanel, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        countdown = new Timer(1000, e -> tick());
        closer = new Timer(RESULT_MS, e -> setVisible(false));
        closer.setRepeats(false);
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (finished) {
                    setVisible(false);
                }
            }
        });
        setVisible(false);
    }

    public void setMyName(String myName) {
        this.myName = myName;
    }

    /** 내가 결투 중인지 (다른 사람 결투는 내 결투를 가리지 않게) */
    boolean inMyDuel() {
        return isVisible() && mine && !finished;
    }

    /** {@code DUEL_START|duelId|game|attacker|defender|round|title|question|choices|seconds} */
    public void start(Message m) {
        int id = m.intArg(0);
        String attacker = m.arg(2);
        String defender = m.arg(3);
        boolean isMine = myName.equals(attacker) || myName.equals(defender);
        if (inMyDuel() && id != duelId) {
            return;
        }
        closer.stop();
        duelId = id;
        mine = isMine;
        finished = false;
        String game = switch (m.arg(1)) {
            case "RPS" -> "가위바위보";
            case "MATH" -> "암산";
            case "QUIZ" -> "넌센스 퀴즈";
            default -> m.arg(1);
        };
        titleLabel.setText("결투! " + attacker + " vs " + defender);
        subLabel.setText("「" + m.arg(5) + "」을(를) 걸고 · " + game);
        questionLabel.setText(html(m.arg(6)));
        choicePanel.removeAll();
        choiceButtons.clear();
        String[] choices = m.arg(7).split(Protocol.LIST_SEPARATOR);
        for (int i = 0; i < choices.length; i++) {
            int index = i;
            JButton b = new JButton(choices[i]);
            b.setFont(Theme.BOLD.deriveFont(15f));
            b.setMargin(new java.awt.Insets(2, 4, 2, 4));
            b.setEnabled(mine);
            b.addActionListener(e -> choose(index));
            choiceButtons.add(b);
            choicePanel.add(b);
        }
        secondsLeft = m.intArg(8);
        updateStatus(mine ? "골라 주세요" : "관전 중");
        countdown.restart();
        setVisible(true);
        revalidate();
        repaint();
    }

    /** {@code DUEL_RESULT|duelId|winner|attacker|defender|round|text} */
    public void finish(Message m) {
        if (m.intArg(0) != duelId) {
            return;
        }
        finished = true;
        countdown.stop();
        choiceButtons.forEach(b -> b.setEnabled(false));
        String winner = m.arg(1);
        boolean cancelled = Protocol.NONE.equals(winner);
        questionLabel.setText(cancelled ? "결투 취소" : winner.equals(myName) ? "승리!" : mine ? "패배..." : winner + " 승리");
        questionLabel.setForeground(cancelled ? Theme.TEXT_DIM
                : winner.equals(myName) ? Theme.GOOD : mine ? Theme.BAD : Theme.GOLD_LIGHT);
        statusLabel.setText(html(m.arg(5), 350));
        statusLabel.setForeground(Theme.TEXT);
        closer.restart();
    }

    public void reset() {
        countdown.stop();
        closer.stop();
        duelId = -1;
        mine = false;
        finished = false;
        setVisible(false);
    }

    private void choose(int index) {
        if (!mine || finished) {
            return;
        }
        choiceButtons.forEach(b -> b.setEnabled(false));
        choiceButtons.get(index).setForeground(Theme.GOLD_LIGHT);
        sender.accept(Message.of(Protocol.REQ_DUEL_ANSWER, duelId, index));
        updateStatus("골랐습니다. 상대를 기다리는 중");
    }

    private void tick() {
        if (secondsLeft > 0) {
            secondsLeft--;
        }
        String now = statusLabel.getText();
        int cut = now.lastIndexOf(" · ");
        updateStatus(cut >= 0 ? now.substring(0, cut) : now);
    }

    private void updateStatus(String text) {
        questionLabel.setForeground(Theme.TEXT);
        statusLabel.setForeground(Theme.TEXT_DIM);
        statusLabel.setText(text + " · " + secondsLeft + "초");
    }

    private static String html(String s) {
        return "<html><div style='text-align:center'>"
                + s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</div></html>";
    }

    /** 폭을 정해 줄바꿈 */
    private static String html(String s, int width) {
        return "<html><div style='text-align:center;width:" + width + "px'>"
                + s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</div></html>";
    }

    // 테스트용
    List<JButton> choiceButtons() {
        return choiceButtons;
    }

    String question() {
        return questionLabel.getText();
    }

    String status() {
        return statusLabel.getText();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(Theme.CARD.getRed(), Theme.CARD.getGreen(), Theme.CARD.getBlue(), 245));
        g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
        g.setColor(Theme.BAD);
        g.setStroke(new BasicStroke(2.2f));
        g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
        g.dispose();
    }
}
