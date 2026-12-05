package liarauction.client.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import liarauction.common.Avatar;
import liarauction.common.GameConfig;
import liarauction.common.Message;
import liarauction.common.Protocol;

/**
 * 방 대기 화면: 방 이름, 참가자(캐릭터 그림), 방장, 준비 상태, 방 채팅. 방장은 시작, 나머지는 준비.
 * 오른쪽에서 내 캐릭터(동물·색)를 고른다 (#75). 준비한 뒤에는 준비를 풀어야 바꿀 수 있다.
 */
public final class RoomPanel extends JPanel {

    private final JLabel titleLabel = new JLabel("방", SwingConstants.CENTER);
    private final DefaultListModel<String> playerModel = new DefaultListModel<>();
    private final JScrollPane playerScroll;
    private final JLabel hintLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JButton readyButton = new JButton("준비");
    private final JButton startButton = new JButton("게임 시작");
    private final JButton leaveButton = new JButton("방 나가기");
    private final ChatPanel chat;
    /** 참가자 목록과 같은 순서의 캐릭터 */
    private final java.util.List<Avatar> listAvatars = new java.util.ArrayList<>();
    /** 내 캐릭터 고르기 */
    private final CharacterPicker picker;

    private int maxPlayers = GameConfig.MAX_PLAYERS;
    private boolean amHost;
    private boolean amReady;

    public RoomPanel(Consumer<Message> sender) {
        super(new BorderLayout(8, 8));
        Theme.clear(this);
        setBorder(BorderFactory.createEmptyBorder(70, 60, 16, 60));

        Theme.title(titleLabel);
        add(titleLabel, BorderLayout.NORTH);

        JList<String> playerList = new JList<>(playerModel);
        playerList.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                label.setIcon(index < listAvatars.size() ? AnimalPainter.icon(listAvatars.get(index), 40) : null);
                label.setIconTextGap(10);
                return label;
            }
        });
        playerList.setFont(Theme.BODY.deriveFont(17f));
        playerList.setBackground(Theme.FIELD);
        playerList.setForeground(Theme.TEXT);
        playerList.setFixedCellHeight(46);
        playerScroll = Theme.scroll(new JScrollPane(playerList));
        Theme.hint(hintLabel);
        hintLabel.setFont(Theme.BODY);
        hintLabel.setForeground(Theme.GOLD_LIGHT);

        JPanel center = Theme.clear(new JPanel(new BorderLayout(4, 8)));
        center.add(playerScroll, BorderLayout.CENTER);
        center.add(hintLabel, BorderLayout.SOUTH);
        picker = new CharacterPicker(sender);
        center.add(picker, BorderLayout.EAST);
        add(center, BorderLayout.CENTER);

        readyButton.addActionListener(e -> sender.accept(Message.of(Protocol.REQ_READY, !amReady)));
        startButton.addActionListener(e -> sender.accept(Message.of(Protocol.REQ_START)));
        leaveButton.addActionListener(e -> sender.accept(Message.of(Protocol.REQ_LEAVE_ROOM)));
        JPanel buttons = Theme.clear(new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 4)));
        buttons.add(readyButton);
        buttons.add(startButton);
        buttons.add(leaveButton);

        chat = new ChatPanel(sender, "방 채팅");
        JPanel south = Theme.clear(new JPanel(new BorderLayout(4, 4)));
        south.add(buttons, BorderLayout.NORTH);
        south.add(chat, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
    }

    /** {@code ROOM_JOINED|roomId|name|maxPlayers|locked} */
    public void enter(int roomId, String name, int maxPlayers, boolean locked) {
        this.maxPlayers = maxPlayers;
        titleLabel.setText((locked ? "[비밀방] " : "") + roomId + "번 방 - " + name);
        chat.clear();
        chat.addSystem(name + " 방에 들어왔습니다");
        playerModel.clear();
        hintLabel.setText(" ");
        readyButton.setVisible(false);
        startButton.setVisible(false);
    }

    /** 지난 게임 결과를 보고 있는 사람이 없을 때 */
    public void update(String myName, String host, List<String> players, List<String> readyPlayers) {
        update(myName, host, players, readyPlayers, List.of());
    }

    /** 캐릭터를 모를 때 (모두 기본 캐릭터) */
    public void update(String myName, String host, List<String> players, List<String> readyPlayers,
            List<String> viewingResults) {
        update(myName, host, players, readyPlayers, viewingResults, List.of());
    }

    /**
     * {@code ROOM_STATE|host|players|readyPlayers|viewingResults|characters}.
     * viewingResults는 게임이 끝난 뒤 아직 경매장에서 결과를 보고 있는 사람 (#78),
     * characters는 players와 같은 순서의 캐릭터 (#75)
     */
    public void update(String myName, String host, List<String> players, List<String> readyPlayers,
            List<String> viewingResults, List<Avatar> characters) {
        amHost = myName.equals(host);
        amReady = readyPlayers.contains(myName);
        listAvatars.clear();
        for (int i = 0; i < players.size(); i++) {
            listAvatars.add(i < characters.size() ? characters.get(i) : Avatar.defaultFor(i));
        }
        int me = players.indexOf(myName);
        if (me >= 0) {
            picker.show(listAvatars.get(me), !amReady || amHost);
        }

        playerScroll.setBorder(Theme.goldBorder("참가자 " + players.size() + " / " + maxPlayers + "명"));
        playerModel.clear();
        int notReady = 0;
        for (String name : players) {
            boolean isHost = name.equals(host);
            boolean isReady = readyPlayers.contains(name);
            boolean viewing = viewingResults.contains(name);
            if ((!isHost && !isReady) || viewing) {
                notReady++;
            }
            String status = viewing ? (isHost ? "방장 · " : "") + "결과 보는 중"
                    : isHost ? "방장" : (isReady ? "준비 완료" : "대기 중");
            playerModel.addElement(name + (name.equals(myName) ? " (나)" : "") + "  -  " + status);
        }

        boolean enough = players.size() >= GameConfig.MIN_PLAYERS;
        readyButton.setVisible(!amHost);
        readyButton.setText(amReady ? "준비 취소" : "준비");
        startButton.setVisible(amHost);
        startButton.setEnabled(amHost && enough && notReady == 0);

        if (!enough) {
            hintLabel.setText(GameConfig.MIN_PLAYERS + "명 이상 모이면 시작할 수 있습니다");
        } else if (!viewingResults.isEmpty()) {
            hintLabel.setText("지난 게임 결과를 보고 있는 사람이 돌아오면 시작할 수 있습니다");
        } else if (notReady > 0) {
            hintLabel.setText(amHost
                    ? "모두 준비하면 시작할 수 있습니다 (" + notReady + "명 대기 중)"
                    : "모두 준비하면 방장이 시작합니다");
        } else {
            hintLabel.setText(amHost ? "모두 준비했습니다. 게임을 시작하세요" : "방장이 시작하기를 기다리는 중...");
        }
    }

    public ChatPanel chat() {
        return chat;
    }

    /** 캐릭터 고르기 칸 (테스트용) */
    CharacterPicker picker() {
        return picker;
    }

    /** 내 캐릭터 고르기: 미리보기, 동물 버튼, 색 버튼 (#75) */
    static final class CharacterPicker extends JPanel {
        private final Consumer<Message> sender;
        private final Preview preview = new Preview();
        private final java.util.Map<Avatar.Species, JButton> speciesButtons = new java.util.EnumMap<>(Avatar.Species.class);
        private final JButton[] colorButtons = new JButton[Avatar.COLORS];
        private final JLabel note = new JLabel(" ", SwingConstants.CENTER);
        private Avatar current = Avatar.defaultFor(0);
        private boolean editable = true;

        CharacterPicker(Consumer<Message> sender) {
            super(new BorderLayout(0, 6));
            this.sender = sender;
            Theme.card(this, "내 캐릭터");
            setPreferredSize(new java.awt.Dimension(250, 0));
            add(preview, BorderLayout.CENTER);

            JPanel species = Theme.clear(new JPanel(new java.awt.GridLayout(0, 3, 4, 4)));
            for (Avatar.Species s : Avatar.Species.values()) {
                JButton b = new JButton(s.label());
                b.setFont(Theme.SMALL);
                b.setMargin(new java.awt.Insets(2, 2, 2, 2));
                b.addActionListener(e -> choose(new Avatar(s, current.color())));
                speciesButtons.put(s, b);
                species.add(b);
            }
            JPanel colors = Theme.clear(new JPanel(new java.awt.GridLayout(1, Avatar.COLORS, 4, 0)));
            for (int c = 0; c < Avatar.COLORS; c++) {
                int color = c;
                JButton b = new JButton();
                b.setToolTipText(AnimalPainter.FUR_NAMES[c]);
                b.setPreferredSize(new java.awt.Dimension(30, 26));
                b.setMargin(new java.awt.Insets(0, 0, 0, 0));
                b.setIcon(swatch(AnimalPainter.FUR[c], false));
                b.addActionListener(e -> choose(new Avatar(current.species(), color)));
                colorButtons[c] = b;
                colors.add(b);
            }
            note.setFont(Theme.SMALL);
            note.setForeground(Theme.TEXT_DIM);
            JPanel controls = Theme.clear(new JPanel(new BorderLayout(0, 6)));
            controls.add(species, BorderLayout.NORTH);
            controls.add(colors, BorderLayout.CENTER);
            controls.add(note, BorderLayout.SOUTH);
            add(controls, BorderLayout.SOUTH);
        }

        /** 털 색 견본 */
        private static javax.swing.Icon swatch(java.awt.Color color, boolean selected) {
            return new javax.swing.Icon() {
                @Override
                public void paintIcon(java.awt.Component c, java.awt.Graphics g, int x, int y) {
                    g.setColor(color);
                    g.fillRoundRect(x, y, 18, 14, 5, 5);
                    if (selected) {
                        g.setColor(Theme.GOLD_LIGHT);
                        g.drawRoundRect(x - 2, y - 2, 21, 17, 6, 6);
                        g.drawRoundRect(x - 1, y - 1, 19, 15, 6, 6);
                    }
                }

                @Override
                public int getIconWidth() {
                    return 18;
                }

                @Override
                public int getIconHeight() {
                    return 14;
                }
            };
        }

        /** 서버가 알려 준 내 캐릭터. editable이 아니면(준비 완료) 버튼을 막는다 */
        void show(Avatar avatar, boolean editable) {
            this.current = avatar;
            this.editable = editable;
            for (Avatar.Species s : Avatar.Species.values()) {
                JButton b = speciesButtons.get(s);
                b.setEnabled(editable);
                b.setForeground(s == avatar.species() ? Theme.GOLD_LIGHT : Theme.TEXT);
                b.setFont(s == avatar.species() ? Theme.BOLD.deriveFont(12f) : Theme.SMALL);
            }
            for (int c = 0; c < colorButtons.length; c++) {
                colorButtons[c].setEnabled(editable);
                colorButtons[c].setIcon(swatch(AnimalPainter.FUR[c], c == avatar.color()));
            }
            note.setText(editable ? avatar.species().label() + " · " + AnimalPainter.FUR_NAMES[avatar.color()]
                    : "준비를 풀면 바꿀 수 있습니다");
            preview.repaint();
        }

        Avatar current() {
            return current;
        }

        JButton speciesButton(Avatar.Species species) {
            return speciesButtons.get(species);
        }

        JButton colorButton(int color) {
            return colorButtons[color];
        }

        private void choose(Avatar avatar) {
            if (editable && !avatar.equals(current)) {
                sender.accept(Message.of(Protocol.REQ_CHARACTER, avatar.species().name(), avatar.color()));
            }
        }

        /** 큰 앞모습 */
        private final class Preview extends JPanel {
            Preview() {
                setOpaque(false);
                setPreferredSize(new java.awt.Dimension(140, 140));
            }

            @Override
            protected void paintComponent(java.awt.Graphics g) {
                super.paintComponent(g);
                int size = Math.min(getWidth(), getHeight()) - 8;
                AnimalPainter.paint((java.awt.Graphics2D) g, current, false,
                        (getWidth() - size) / 2, (getHeight() - size) / 2, size);
            }
        }
    }
}
