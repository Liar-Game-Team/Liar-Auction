package liarauction.client.ui;

import java.awt.CardLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.WindowConstants;
import liarauction.client.ServerConnection;
import liarauction.common.Message;
import liarauction.common.Protocol;

/**
 * 메인 창. 화면 전환: 로그인 → 방 목록 → 방 → 게임 → (끝나면 결과를 보다가 "대기실로") 방 → (나가기) 방 목록.
 * 로그인·방 목록·방 메시지는 여기서, 나머지 게임 메시지는 {@link GamePanel}에서 처리한다.
 * 채팅과 오류는 지금 보고 있는 화면의 채팅 칸에 보여 준다.
 */
public final class MainFrame extends JFrame {

    private static final String LOGIN = "login";
    private static final String ROOM_LIST = "roomList";
    private static final String ROOM = "room";
    private static final String GAME = "game";

    private final CardLayout cards = new CardLayout();
    private final JPanel root = Theme.clear(new JPanel(cards));
    private final LoginPanel loginPanel = new LoginPanel(this::connect);
    private final RoomListPanel roomListPanel = new RoomListPanel(this::send);
    private final RoomPanel roomPanel = new RoomPanel(this::send);
    /** 효과음과 배경음악, 소리 끄기는 모든 화면이 같이 쓴다 */
    private final Sounds sounds = new Sounds();
    private final BackgroundMusic music = new BackgroundMusic(sounds);
    /** 방 목록·대기실의 소리 끄기 버튼 (게임 화면은 상태줄에 있음) */
    private final SoundButton lobbySound = new SoundButton(sounds);
    private final GamePanel gamePanel = new GamePanel(this::send, sounds);

    private ServerConnection connection;
    private String myName;
    /** 지금 보이는 화면 (채팅·오류를 어디에 보여 줄지) */
    private String screen = LOGIN;

    public MainFrame() {
        super("라이어 경매");
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(1120, 820);
        // 화면 절반에 붙여도 되게 (#95, #114). 좁은 창은 작품 글자를 그림 아래로 내린다
        setMinimumSize(new java.awt.Dimension(720, 720));
        setLocationByPlatform(true);

        root.add(loginPanel, LOGIN);
        root.add(roomListPanel, ROOM_LIST);
        root.add(roomPanel, ROOM);
        root.add(gamePanel, GAME);
        HallBackground hall = new HallBackground(new java.awt.BorderLayout());
        javax.swing.JLayeredPane layers = new javax.swing.JLayeredPane();
        layers.setLayout(new java.awt.LayoutManager() {
            @Override
            public void layoutContainer(java.awt.Container parent) {
                root.setBounds(0, 0, parent.getWidth(), parent.getHeight());
                java.awt.Dimension d = lobbySound.getPreferredSize();
                lobbySound.setBounds(parent.getWidth() - d.width - 10, 8, d.width, d.height);
            }

            @Override
            public java.awt.Dimension preferredLayoutSize(java.awt.Container parent) {
                return root.getPreferredSize();
            }

            @Override
            public java.awt.Dimension minimumLayoutSize(java.awt.Container parent) {
                return root.getMinimumSize();
            }

            @Override
            public void addLayoutComponent(String name, java.awt.Component comp) {
            }

            @Override
            public void removeLayoutComponent(java.awt.Component comp) {
            }
        });
        layers.add(root, javax.swing.JLayeredPane.DEFAULT_LAYER);
        layers.add(lobbySound, javax.swing.JLayeredPane.PALETTE_LAYER);
        hall.add(layers, java.awt.BorderLayout.CENTER);
        music.start();
        setContentPane(hall);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                disconnect();
            }
        });
    }

    private void connect(String host, int port, String nickname) {
        // 접속은 시간이 걸릴 수 있어 Swing 스레드 밖에서
        new Thread(() -> {
            try {
                ServerConnection conn = ServerConnection.connect(host, port, this::onMessage, this::onDisconnect);
                javax.swing.SwingUtilities.invokeLater(() -> {
                    connection = conn;
                    send(Message.of(Protocol.REQ_LOGIN, nickname));
                });
            } catch (IOException e) {
                javax.swing.SwingUtilities.invokeLater(
                        () -> loginPanel.showError("접속 실패: " + e.getMessage()));
            }
        }, "connect").start();
    }

    private void send(Message msg) {
        if (connection != null) {
            connection.send(msg);
        }
    }

    private void onMessage(Message msg) {
        switch (msg.command()) {
            case Protocol.LOGIN_OK -> {
                myName = msg.arg(0);
                roomListPanel.enter(myName);
                show(ROOM_LIST);
            }
            case Protocol.LOGIN_FAIL -> {
                disconnect();
                loginPanel.showError(msg.arg(0));
            }
            case Protocol.ROOM_LIST -> roomListPanel.update(RoomListPanel.parse(msg.arg(0)));
            case Protocol.ROOM_JOINED -> {
                roomPanel.enter(msg.intArg(0), msg.arg(1), msg.intArg(2), msg.boolArg(3));
                show(ROOM);
            }
            case Protocol.ROOM_LEFT -> {
                gamePanel.stop();
                roomListPanel.returned();
                show(ROOM_LIST);
            }
            case Protocol.ROOM_STATE -> {
                gamePanel.stop();
                roomPanel.update(myName, msg.arg(0), splitNames(msg.arg(1)), splitNames(msg.arg(2)),
                        splitNames(msg.arg(3)), liarauction.common.Avatar.parseList(msg.arg(4)));
                show(ROOM);
            }
            case Protocol.GAME_START -> {
                gamePanel.startGame(myName, splitNames(msg.arg(0)), msg.intArg(1), msg.intArg(2),
                        liarauction.common.Avatar.parseList(msg.arg(3)));
                show(GAME);
            }
            case Protocol.BROADCAST_CHAT -> {
                switch (screen) {
                    case ROOM_LIST -> roomListPanel.chat().addChat(msg.arg(0), msg.arg(1));
                    case ROOM -> roomPanel.chat().addChat(msg.arg(0), msg.arg(1));
                    default -> gamePanel.handle(msg);
                }
            }
            case Protocol.ERROR -> {
                switch (screen) {
                    case ROOM_LIST -> JOptionPane.showMessageDialog(
                            this, msg.arg(0), "알림", JOptionPane.INFORMATION_MESSAGE);
                    case ROOM -> roomPanel.chat().addSystem("오류: " + msg.arg(0));
                    default -> gamePanel.handle(msg);
                }
            }
            default -> gamePanel.handle(msg);
        }
    }

    private void show(String name) {
        screen = name;
        cards.show(root, name);
        lobbySound.setVisible(!GAME.equals(name));
        music.setInGame(GAME.equals(name));
    }

    private void onDisconnect() {
        connection = null;
        gamePanel.stop();
        String message = screen.equals(GAME)
                ? "게임 중 서버와 연결이 끊어졌습니다. 진행 중인 게임은 종료되었을 수 있습니다. 로그인 화면으로 돌아갑니다."
                : "서버와 연결이 끊어졌습니다. 로그인 화면으로 돌아갑니다.";
        JOptionPane.showMessageDialog(this, message, "연결 끊김", JOptionPane.WARNING_MESSAGE);
        loginPanel.reset();
        show(LOGIN);
    }

    private void disconnect() {
        if (connection != null) {
            connection.close();
            connection = null;
        }
    }

    /** 쉼표로 이은 닉네임 목록 (빈 문자열이면 빈 목록) */
    static List<String> splitNames(String joined) {
        if (joined.isEmpty()) {
            return List.of();
        }
        return Arrays.asList(joined.split(Protocol.LIST_SEPARATOR));
    }
}
