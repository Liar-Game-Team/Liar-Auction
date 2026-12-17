package liarauction.client.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import liarauction.common.GameConfig;
import liarauction.common.Item;
import liarauction.common.Message;
import liarauction.common.Phase;
import liarauction.common.Protocol;

/** Private rumors, consumable items, and final game details. */
public final class InfoPanel extends JPanel {

    /** 정보 창 너비 */
    static final int WIDTH = 250;

    private final JTextArea infoArea = new JTextArea();
    private final JLabel inventoryLabel = new JLabel();
    /** 히든 미션 (나만 보임), 받기 전에는 숨김 */
    private final JTextArea missionArea = new JTextArea();
    private final JScrollPane missionBox = new JScrollPane(missionArea,
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    private final JButton certificateButton = new JButton();
    private final JButton jammerButton = new JButton();
    private final JLabel certificateCount = new JLabel();
    private final JLabel jammerCount = new JLabel();
    /** 뺏기 (#50): 게임 중 아무 때나 */
    private final JButton stealButton = new JButton();
    private final JLabel stealCount = new JLabel();
    private int steals;
    private boolean dueling;
    private Runnable stealAction = () -> { };
    /** 아이템 줄 (아이템이 늘면 여기에 줄을 더한다) */
    private final JPanel itemRows;
    /** 보유 작품 창 열기 (#77) */
    private final JButton ownedButton = new JButton("보유 작품 (0)");
    private Runnable ownedAction = () -> { };
    private int certificates;
    private int jammers;
    private int round;
    private int totalRounds = GameConfig.BASE_ROUNDS;
    private Phase phase = Phase.WAITING;

    /** 아래쪽: (입찰 버튼) · 아이템 함 · 보유 작품 버튼 */
    private final JPanel south = Theme.clear(new JPanel(new BorderLayout(0, 6)));

    public InfoPanel(Consumer<Message> sender) {
        super(new BorderLayout(4, 6));
        Theme.card(this, "소문 및 아이템 (나만 보임)");
        // 경매장이 넓게 보이도록 좁게 (#76)
        setPreferredSize(new Dimension(WIDTH, 0));

        Theme.log(infoArea);
        infoArea.setEditable(false);
        infoArea.setLineWrap(true);
        infoArea.setWrapStyleWord(true);
        add(Theme.scroll(new JScrollPane(infoArea)), BorderLayout.CENTER);

        Theme.log(missionArea);
        missionArea.setForeground(Theme.GOLD_LIGHT);
        missionArea.setEditable(false);
        missionArea.setLineWrap(true);
        missionArea.setWrapStyleWord(true);
        Theme.scroll(missionBox);
        missionBox.setBorder(Theme.goldBorder("히든 미션"));
        missionBox.setPreferredSize(new Dimension(WIDTH - 40, 96));
        missionBox.setVisible(false);
        add(missionBox, BorderLayout.NORTH);

        // 아이템 함 (#13): 아이템마다 그림, 이름, 남은 개수, 사용 버튼
        JPanel itemPanel = Theme.clear(new JPanel(new BorderLayout(2, 4)));
        itemPanel.setBorder(Theme.goldBorder("아이템 함"));
        inventoryLabel.setForeground(Theme.TEXT_DIM);
        inventoryLabel.setFont(Theme.SMALL);
        itemPanel.add(inventoryLabel, BorderLayout.SOUTH);
        itemRows = Theme.clear(new JPanel(new GridLayout(0, 1, 0, 4)));
        certificateButton.addActionListener(
                e -> sender.accept(Message.of(Protocol.REQ_USE_ITEM, Item.CERTIFICATE.name())));
        jammerButton.addActionListener(
                e -> sender.accept(Message.of(Protocol.REQ_USE_ITEM, Item.JAMMER.name())));
        itemRows.add(itemRow(ItemIcons.CERTIFICATE, "감정서", "이번 작품 진위·가치", certificateCount, certificateButton));
        itemRows.add(itemRow(ItemIcons.JAMMER, "교란", "다음 라운드 거짓 소문", jammerCount, jammerButton));
        stealButton.addActionListener(e -> stealAction.run());
        itemRows.add(itemRow(ItemIcons.STEAL, "뺏기", "아무 때나: 상대 작품을 걸고 미니게임 결투", stealCount, stealButton));
        itemPanel.add(itemRows, BorderLayout.CENTER);
        ownedButton.addActionListener(e -> ownedAction.run());
        south.add(itemPanel, BorderLayout.CENTER);
        south.add(ownedButton, BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);
        updateInventory();
    }

    /** 게임 화면의 입찰 버튼을 아이템 함 바로 위에 둔다 (#76) */
    void setBidBar(javax.swing.JComponent bidBar) {
        south.add(bidBar, BorderLayout.NORTH);
        revalidate();
    }

    /** 이번 게임에서 히든 미션을 받았는지 */
    boolean hasMission() {
        return missionBox.isVisible();
    }

    /** {@code MISSION}: 위쪽에 계속 보이게 두고 기록에도 남긴다 */
    public void showMission(String text) {
        missionArea.setText(text);
        missionArea.setCaretPosition(0);
        missionBox.setVisible(true);
        revalidate();
        append("[히든 미션] " + text);
    }

    public void showRumor(String text) {
        append("[소문] " + text);
    }

    public void showItemResult(String item, String text) {
        String label = switch (Item.valueOf(item)) {
            case CERTIFICATE -> "감정서";
            case JAMMER -> "교란";
            case STEAL -> "뺏기";
        };
        append("[" + label + "] " + text);
    }

    public void updateItems(int certificates, int jammers) {
        updateItems(certificates, jammers, steals);
    }

    /** {@code ITEMS|certificates|jammers|steals} */
    public void updateItems(int certificates, int jammers, int steals) {
        if (certificates < 0 || jammers < 0 || steals < 0) {
            throw new IllegalArgumentException("아이템 수는 음수일 수 없습니다");
        }
        this.certificates = certificates;
        this.jammers = jammers;
        this.steals = steals;
        updateInventory();
    }

    /** "뺏기" 사용을 누르면 할 일 (대상 고르기 창) */
    public void setStealAction(Runnable action) {
        this.stealAction = action;
    }

    /** 내가 결투 중이면 뺏기를 막는다 */
    public void setDueling(boolean dueling) {
        this.dueling = dueling;
        updateInventory();
    }

    /** 뺏기 사용 버튼 (테스트용) */
    JButton stealButton() {
        return stealButton;
    }

    public void setRound(int round) {
        this.round = round;
        updateInventory();
    }

    public void setTotalRounds(int totalRounds) {
        if (totalRounds < 1) {
            throw new IllegalArgumentException("총 라운드는 양수여야 합니다");
        }
        this.totalRounds = totalRounds;
        updateInventory();
    }

    public void setPhase(Phase phase) {
        this.phase = phase;
        updateInventory();
    }

    /** "보유 작품" 버튼을 누르면 할 일 */
    public void setOwnedAction(Runnable action) {
        this.ownedAction = action;
    }

    /** 보유 작품 수 표시 */
    public void setOwnedCount(int count) {
        ownedButton.setText("보유 작품 (" + count + ")");
    }

    /** 보유 작품 버튼 (테스트용) */
    JButton ownedButton() {
        return ownedButton;
    }

    public void addLine(String text) {
        append(text);
    }

    public void clear() {
        infoArea.setText("");
        missionArea.setText("");
        missionBox.setVisible(false);
        setOwnedCount(0);
        certificates = 0;
        jammers = 0;
        steals = 0;
        dueling = false;
        round = 0;
        phase = Phase.WAITING;
        updateInventory();
    }

    private void updateInventory() {
        boolean revealPhase = phase == Phase.REVEAL;
        inventoryLabel.setText(revealPhase ? "지금 쓸 수 있습니다 (작품 공개 중)" : "작품이 공개될 때 쓸 수 있습니다");
        setCount(certificateCount, certificates);
        certificateButton.setText("사용");
        certificateButton.setEnabled(revealPhase && certificates > 0);
        setCount(jammerCount, jammers);
        jammerButton.setText("사용");
        jammerButton.setEnabled(
                revealPhase && jammers > 0 && round > 0 && round < totalRounds);
        jammerButton.setToolTipText(round >= totalRounds ? "마지막 라운드에는 쓸 수 없습니다" : "다음 라운드 거짓 소문");
        setCount(stealCount, steals);
        stealButton.setText("사용");
        boolean playing = phase != Phase.WAITING && phase != Phase.GAME_OVER && round > 0;
        stealButton.setEnabled(playing && steals > 0 && !dueling);
    }

    private static void setCount(JLabel label, int count) {
        label.setText("×" + count);
        label.setForeground(count > 0 ? Theme.GOLD_LIGHT : Theme.TEXT_DIM);
    }

    /** 아이템 한 줄: [그림] 이름 / 설명   ×개수 [사용] */
    static JPanel itemRow(javax.swing.Icon icon, String name, String description, JLabel count, JButton use) {
        JPanel row = Theme.clear(new JPanel(new BorderLayout(6, 0)));
        JLabel title = new JLabel(name, icon, JLabel.LEFT);
        title.setToolTipText(description);
        use.setToolTipText(description);
        title.setFont(Theme.BOLD.deriveFont(13f));
        title.setForeground(Theme.TEXT);
        title.setIconTextGap(6);
        count.setFont(Theme.BOLD);
        use.setFont(Theme.SMALL);
        use.setMargin(new java.awt.Insets(2, 8, 2, 8));
        JPanel right = Theme.clear(new JPanel(new BorderLayout(6, 0)));
        right.add(count, BorderLayout.WEST);
        right.add(use, BorderLayout.EAST);
        row.add(title, BorderLayout.CENTER);
        row.add(right, BorderLayout.EAST);
        return row;
    }

    /** 감정서 사용 버튼 (테스트용) */
    JButton certificateButton() {
        return certificateButton;
    }

    /** 교란 사용 버튼 (테스트용) */
    JButton jammerButton() {
        return jammerButton;
    }

    private void append(String line) {
        infoArea.append(line + "\n");
        infoArea.setCaretPosition(infoArea.getDocument().getLength());
    }
}
