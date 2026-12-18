package liarauction.client.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.LayoutManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import liarauction.common.GameConfig;
import liarauction.common.Message;
import liarauction.common.Phase;
import liarauction.common.PixelDrawing;
import liarauction.common.Protocol;

/**
 * 게임 화면. 서버 메시지를 받아 각 영역으로 나눠 준다.
 * <pre>
 * ┌──────────── 상태 (라운드, 단계, 시간, 내 현금) ──────────┐
 * │  진행자 (말풍선)               │                        │
 * │  경매 작품 카드 (파트 A)        │  소문·아이템·미션 (B)   │
 * └────────────────────────────────┴────────────────────────┘
 *   + 위에 떠 있는 채팅창 (#39, 드래그·접기)
 * </pre>
 */
public final class GamePanel extends JPanel {

    private final StatusPanel status = new StatusPanel();
    private final AuctionPanel auction;
    private final DrawingPanel drawing;
    private final CardLayout stageCards = new CardLayout();
    private final JPanel stageContent = Theme.clear(new JPanel(stageCards));
    private final InfoPanel info;
    private final ChatPanel chat;
    /** 떠 있는 채팅창 (#39) */
    private final FloatingChat floatingChat;
    private Phase lastPhase;
    /** 진행자 (#40) */
    private final HostPanel host = new HostPanel();
    private final PlayerGallery players = new PlayerGallery();
    private final HostScript script = new HostScript();
    /** 게임 결과 줄 (GAME_OVER가 오면 결과 화면으로) */
    private final List<ResultBoard.PlayerRow> resultPlayers = new ArrayList<>();
    private final List<ResultBoard.ArtworkRow> resultArtworks = new ArrayList<>();
    /** 라운드 → 낙찰 결과 (결과 화면에 낙찰가를 보여 주려고 모아 둠, #79) */
    private final Map<Integer, ResultBoard.Sale> sales = new HashMap<>();
    /** 라운드 → 플레이어가 그린 작품 그림 */
    private final Map<Integer, PixelDrawing> roundDrawings = new HashMap<>();
    /** 지난 게임 결과 화면, 게임 중이면 null */
    private ResultBoard resultBoard;
    /** 라운드 → 작품 이름·작가 (START_ROUND) */
    private final Map<Integer, String[]> roundArtworks = new HashMap<>();
    /** 내가 가진 작품 (#77) */
    private final List<OwnedArtworksWindow.Owned> owned = new ArrayList<>();
    private final OwnedArtworksWindow ownedWindow = new OwnedArtworksWindow();
    /** 라운드 → 지금 가진 사람 (낙찰, 결투로 바뀜) (#50) */
    private final Map<Integer, String> owners = new HashMap<>();
    /** 지금 게임에 남은 사람 */
    private final List<String> playing = new ArrayList<>();
    private final StealPicker stealPicker;
    private final DuelWindow duelWindow;
    /** 감정서 두루마리 (#13) */
    private final CertificateScroll scroll = new CertificateScroll();
    private String currentTitle = "";
    private boolean showingResult;
    private final FullScreenReveal reveal = new FullScreenReveal();
    /** 낙찰·유찰 도장 (#100) */
    private final RoundStamp stamp = new RoundStamp();
    /** 효과음 (#98) */
    private final Sounds sounds;
    private String myName = "";
    /** 커튼이 열리면 경매사가 할 말 */
    private String pendingLine;
    private int currentRound;
    /** 게임이 끝난 뒤 보이는 막대: 결과 다시 보기, 대기실로, 방 나가기 (#78) */
    private final EndBar endBar;
    /** 경매장 안 작품·경매사·참가자 자리 (#76). 배경은 이 패널이 창 전체에 그림 */
    private final HallScene scene;
    /** 입찰 버튼 (소문·아이템 판 안, 아이템 함 위) */
    private final JPanel bidBox;

    /** 소리 없이 (테스트, 미리보기) */
    public GamePanel(Consumer<Message> sender) {
        this(sender, Sounds.silent());
    }

    GamePanel(Consumer<Message> sender, Sounds sounds) {
        super(new BorderLayout());
        this.sounds = sounds;
        status.addSoundButton(sounds);
        reveal.setOnOpened(() -> {
            host.say(pendingLine);
            pendingLine = null;
        });
        // 배경을 직접 그린다: 경매사가 카펫 위에 서도록 벽과 카펫의 경계를 경매사 연단 높이에 맞춤 (#76)
        setOpaque(true);
        setBackground(Theme.WALL);
        auction = new AuctionPanel(sender);
        auction.setOnLastSecond(() -> sounds.play(Sounds.Effect.TICK));
        drawing = new DrawingPanel(sender);
        stageContent.add(centered(auction), "auction");
        stageContent.add(drawing, "drawing");
        info = new InfoPanel(sender);
        info.setOwnedAction(ownedWindow::toggle);
        stealPicker = new StealPicker(sender);
        duelWindow = new DuelWindow(sender);
        info.setStealAction(this::openStealPicker);
        floatingChat = new FloatingChat(sender);
        chat = floatingChat.chat();

        endBar = new EndBar(sender, this::toggleResult);
        JPanel board = Theme.clear(new JPanel(new BorderLayout(10, 10)));
        board.setBorder(javax.swing.BorderFactory.createEmptyBorder(HallScene.VALANCE + 8, 18, 58, 18));
        JPanel north = Theme.clear(new JPanel(new BorderLayout(0, 6)));
        north.add(status, BorderLayout.NORTH);
        north.add(endBar, BorderLayout.SOUTH);
        board.add(north, BorderLayout.NORTH);
        // 가운데는 경매장 장면만 (#76): 작품(쉬는 시간엔 그림판, 끝나면 결과), 작품 옆 연단의 경매사,
        // 앞쪽 바닥에 경매사를 바라보는 참가자. 입찰 버튼은 오른쪽 소문·아이템 창 밑으로
        scene = new HallScene(stageContent, host, players);
        scene.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                repaint();
            }

            @Override
            public void componentMoved(java.awt.event.ComponentEvent e) {
                repaint();
            }
        });
        board.add(scene, BorderLayout.CENTER);
        JPanel bidBar = auction.bidBar();
        bidBar.setLayout(new java.awt.GridLayout(1, 0, 6, 0));
        for (java.awt.Component c : bidBar.getComponents()) {
            if (c instanceof javax.swing.JButton button) {
                // 좁은 판 안에서도 "+100"이 잘리지 않게
                button.setMargin(new java.awt.Insets(6, 2, 6, 2));
                button.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 2, 8, 2));
            }
        }
        // 입찰 버튼은 소문·아이템 판 안, 아이템 함 바로 위
        bidBox = Theme.clear(new JPanel(new BorderLayout()));
        bidBox.setBorder(Theme.goldBorder("입찰"));
        // 상태줄·소문·아이템·결과 막대도 칸으로 나누지 않고 경매장 안에 떠 있는 판으로
        Theme.glass(status, null);
        Theme.glass(info, "소문 및 아이템 (나만 보임)");
        Theme.glass(endBar, null);
        bidBox.add(bidBar, BorderLayout.CENTER);
        info.setBidBar(bidBox);
        board.add(info, BorderLayout.EAST);

        // 아래층에 게임 화면, 위층에 떠 있는 채팅창
        JLayeredPane layers = new JLayeredPane();
        layers.setLayout(new FloatLayout(board, floatingChat, ownedWindow, info, auction.details(), scroll,
                stealPicker, duelWindow, reveal, auction.artworkCanvas(), stamp));
        layers.add(board, JLayeredPane.DEFAULT_LAYER);
        layers.add(floatingChat, JLayeredPane.PALETTE_LAYER);
        layers.add(ownedWindow, JLayeredPane.MODAL_LAYER);
        layers.add(stamp, JLayeredPane.PALETTE_LAYER);
        layers.add(scroll, JLayeredPane.POPUP_LAYER);
        layers.add(stealPicker, JLayeredPane.POPUP_LAYER);
        layers.add(duelWindow, JLayeredPane.DRAG_LAYER);
        layers.add(reveal, JLayeredPane.MODAL_LAYER);
        add(layers, BorderLayout.CENTER);
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                updateInfoVisible();
            }
        });
    }

    /** 이보다 좁은 창에서는 결과를 볼 때 정보 창을 숨겨 표가 잘리지 않게 한다 (#95) */
    private static final int NARROW_WIDTH = 900;

    private void updateInfoVisible() {
        boolean visible = !(showingResult && getWidth() < NARROW_WIDTH);
        if (info.isVisible() != visible) {
            info.setVisible(visible);
            revalidate();
        }
    }

    /** 게임 화면은 꽉 채우고, 채팅창은 처음엔 왼쪽 아래에 두고 그 뒤로는 사용자가 옮긴 자리 (화면 안으로만) */
    private static final class FloatLayout implements LayoutManager {
        private final JPanel board;
        private final FloatingChat chat;
        private final OwnedArtworksWindow ownedWindow;
        private final InfoPanel info;
        private final JPanel details;
        private final CertificateScroll scroll;
        private final StealPicker stealPicker;
        private final DuelWindow duelWindow;
        private final FullScreenReveal reveal;
        private final java.awt.Component art;
        private final RoundStamp stamp;
        private boolean placed;
        private int lastHeight;

        FloatLayout(JPanel board, FloatingChat chat, OwnedArtworksWindow ownedWindow, InfoPanel info,
                JPanel details, CertificateScroll scroll, StealPicker stealPicker, DuelWindow duelWindow,
                FullScreenReveal reveal, java.awt.Component art, RoundStamp stamp) {
            this.art = art;
            this.stamp = stamp;
            this.details = details;
            this.reveal = reveal;
            this.stealPicker = stealPicker;
            this.duelWindow = duelWindow;
            this.board = board;
            this.chat = chat;
            this.ownedWindow = ownedWindow;
            this.info = info;
            this.scroll = scroll;
        }

        @Override
        public void layoutContainer(Container parent) {
            int w = parent.getWidth();
            int h = parent.getHeight();
            board.setBounds(0, 0, w, h);
            reveal.setBounds(0, 0, w, h);
            Dimension size = chat.getPreferredSize();
            if (!placed && w > 0 && h > 0) {
                chat.setBounds(14, h - size.height - 10, size.width, size.height);
                placed = true;
            } else {
                chat.setSize(size);
                // 창 높이가 바뀌면 아래쪽에서의 거리를 유지해 참가자를 가리지 않게 (#95)
                chat.moveTo(chat.getX(), chat.getY() + h - lastHeight);
            }
            lastHeight = h;
            // 보유 작품 창은 오른쪽 정보 창 바로 왼쪽, 아래쪽 (버튼 옆)
            Dimension owned = OwnedArtworksWindow.SIZE;
            int ow = Math.min(owned.width, w - 20);
            int oh = Math.min(owned.height, h - 20);
            // 오른쪽 정보 창 바로 왼쪽 (정보 창 실제 위치 기준, 아직 배치 전이면 선호 너비로)
            board.validate();
            int infoX = info.getWidth() > 0
                    ? javax.swing.SwingUtilities.convertPoint(info.getParent(), info.getLocation(), parent).x
                    : w - 14 - info.getPreferredSize().width;
            int ox = infoX - 10 - ow;
            int oy = h - 58 - oh;
            ownedWindow.setBounds(Math.max(10, ox), Math.max(10, oy), ow, oh);
            // 두루마리는 작품 그림 옆 글자 칸 위에 (그림을 가리지 않게, #94)
            java.awt.Rectangle text = javax.swing.SwingUtilities.convertRectangle(
                    details.getParent(), details.getBounds(), parent);
            Dimension s = CertificateScroll.SIZE;
            int sw = Math.min(s.width, w - 20);
            int sh = Math.min(s.height, h - 20);
            // 글자 칸이 그림 아래에 있으면(좁은 창) 그림을 덮지 않게 글자 칸 위쪽에 맞춘다
            int sy = text.height < sh / 2 ? text.y : text.y + (text.height - sh) / 2;
            scroll.setBounds(clamp(text.x + (text.width - sw) / 2, w - sw - 10), clamp(sy, h - sh - 10), sw, sh);
            // 도장은 그림 위에 (옆의 현재가와 낙찰자는 가리지 않게)
            java.awt.Rectangle picture = javax.swing.SwingUtilities.convertRectangle(
                    art.getParent(), art.getBounds(), parent);
            picture.grow(picture.width / 12, 0);
            stamp.setBounds(picture);
            int stageCenter = (w - info.getPreferredSize().width - 24) / 2;
            // 뺏기 대상 고르기는 아이템 함 왼쪽, 결투 창은 경매장 가운데
            Dimension p = StealPicker.SIZE;
            stealPicker.setBounds(Math.max(10, ox), Math.max(10, h - 58 - p.height), Math.min(p.width, w - 20),
                    Math.min(p.height, h - 20));
            Dimension d = DuelWindow.SIZE;
            int dw = Math.min(d.width, w - 20);
            duelWindow.setBounds(Math.max(10, stageCenter - dw / 2), Math.max(10, (h - d.height) / 2 - 40), dw,
                    Math.min(d.height, h - 20));
        }

        private static int clamp(int value, int max) {
            return Math.max(10, Math.min(value, max));
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            return board.getPreferredSize();
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return board.getMinimumSize();
        }

        @Override
        public void addLayoutComponent(String name, java.awt.Component comp) {
        }

        @Override
        public void removeLayoutComponent(java.awt.Component comp) {
        }
    }

    /**
     * 작품 카드는 벽 가운데 액자처럼: 너비를 그림 비율(4:3) + 글자 칸만큼으로 줄여 가운데에 둔다 (#76).
     * 넓은 창에서 액자가 옆으로만 길어져 그림이 작아 보이지 않게.
     */
    private static JPanel centered(JPanel auction) {
        JPanel holder = Theme.clear(new JPanel(null));
        holder.setLayout(new LayoutManager() {
            @Override
            public void layoutContainer(Container parent) {
                int w = parent.getWidth();
                int h = parent.getHeight();
                int ideal = (int) ((h - 70) * 4 / 3.0) + AuctionPanel.DETAILS_WIDTH + 70;
                int width = Math.max(Math.min(w, 560), Math.min(w, ideal));
                auction.setBounds((w - width) / 2, 0, width, h);
            }

            @Override
            public Dimension preferredLayoutSize(Container parent) {
                return auction.getPreferredSize();
            }

            @Override
            public Dimension minimumLayoutSize(Container parent) {
                return auction.getMinimumSize();
            }

            @Override
            public void addLayoutComponent(String name, java.awt.Component comp) {
            }

            @Override
            public void removeLayoutComponent(java.awt.Component comp) {
            }
        });
        holder.add(auction);
        return holder;
    }

    private java.awt.image.BufferedImage hallCache;
    private java.awt.Rectangle hallSceneAt;

    /** 창 전체가 하나의 경매장 (#76): 작품·경매사 자리에 맞춰 통로·조명·차단봉을 그림 */
    @Override
    protected void paintComponent(java.awt.Graphics g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        java.awt.Rectangle at = scene.getParent() == null || scene.getWidth() <= 0
                ? new java.awt.Rectangle(0, 0, w, h)
                : javax.swing.SwingUtilities.convertRectangle(scene.getParent(), scene.getBounds(), this);
        if (hallCache == null || hallCache.getWidth() != w || hallCache.getHeight() != h || !at.equals(hallSceneAt)) {
            hallCache = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g2 = hallCache.createGraphics();
            HallScene.paintScene(g2, w, h, at);
            g2.dispose();
            hallSceneAt = at;
        }
        g.drawImage(hallCache, 0, 0, null);
    }

    /** 그림판·결과처럼 장면 전체를 쓸 때는 경매사·자리·입찰 버튼을 숨긴다 */
    private void setFullStage(boolean full) {
        scene.setFull(full);
        bidBox.setVisible(!full);
        revalidate();
        repaint();
    }

    /** 떠 있는 채팅창 (테스트·미리보기용) */
    FloatingChat floatingChat() {
        return floatingChat;
    }

    public void startGame(String myName, List<String> players, int startCash, int totalRounds) {
        startGame(myName, players, startCash, totalRounds, List.of());
    }

    /** {@code GAME_START|players|startCash|totalRounds|characters} */
    public void startGame(String myName, List<String> players, int startCash, int totalRounds,
            List<liarauction.common.Avatar> characters) {
        this.myName = myName;
        currentRound = 0;
        reveal.clear();
        stageCards.show(stageContent, "auction");
        this.players.startGame(myName, players, characters);
        resultPlayers.clear();
        resultArtworks.clear();
        sales.clear();
        roundDrawings.clear();
        if (resultBoard != null) {
            stageContent.remove(resultBoard);
            resultBoard = null;
        }
        showingResult = false;
        updateInfoVisible();
        setFullStage(false);
        endBar.setVisible(false);
        auction.clear();
        floatingChat.reset();
        roundArtworks.clear();
        owned.clear();
        ownedWindow.setOwned(owned);
        ownedWindow.setVisible(false);
        scroll.close();
        stamp.clear();
        currentTitle = "";
        owners.clear();
        playing.clear();
        playing.addAll(players);
        stealPicker.setVisible(false);
        duelWindow.reset();
        duelWindow.setMyName(myName);
        chat.setMyName(myName);
        lastPhase = null;
        info.clear();
        info.setTotalRounds(totalRounds);
        status.startGame(myName, players, startCash, totalRounds);
        auction.setCash(startCash);
        auction.setMyName(myName);
        host.clear();
        host.say(script.welcome(players.size(), totalRounds));
        chat.addSystem(players.size() + "명 게임 시작 (" + String.join(", ", players) + "), 총 "
                + totalRounds + "라운드, 브레이크타임은 "
                + GameConfig.breakAfterRound(totalRounds) + "라운드 뒤");
    }

    public void stop() {
        status.stop();
        pendingLine = null;
        auction.clear();
        players.calm();
        stamp.clear();
        reveal.clear();
    }

    /** {@code GAME_START} 이후 받는 메시지 처리 */
    public void handle(Message msg) {
        String line = script.lineFor(msg);
        if (Protocol.START_ROUND.equals(msg.command())) {
            // 경매사는 커튼이 다 열린 뒤 작품을 소개한다 (#114)
            pendingLine = line;
        } else if (!reveal.isActive()) {
            host.say(line);
        }
        try {
            switch (msg.command()) {
                case Protocol.BROADCAST_CHAT -> chat.addChat(msg.arg(0), msg.arg(1));
                case Protocol.START_ROUND -> {
                    currentRound = msg.intArg(0);
                    status.setRound(currentRound);
                    info.setRound(currentRound);
                    auction.showArtwork(msg.arg(1), msg.arg(2), msg.intArg(3));
                    roundArtworks.put(currentRound, new String[] {msg.arg(1), msg.arg(2)});
                    currentTitle = msg.arg(1);
                    scroll.close();
                    stamp.clear();
                    players.calm();
                    reveal.startReveal();
                    sounds.play(Sounds.Effect.CURTAIN);
                    info.addLine("--- 라운드 " + msg.arg(0) + " ---");
                }
                case Protocol.PHASE -> {
                    Phase phase = Phase.valueOf(msg.arg(0));
                    int secondsRemaining = msg.intArg(1);
                    status.setPhase(phase, secondsRemaining);
                    info.setPhase(phase);
                    auction.setAuctionPhase(phase, secondsRemaining);
                    // 협상 때는 채팅창을 펼치고, 경매가 시작되면 입찰 버튼을 가리지 않게 접는다
                    if (phase != lastPhase) {
                        if (phase == Phase.BREAK_TIME) {
                            stamp.clear();
                            drawing.beginDrawing();
                            stageCards.show(stageContent, "drawing");
                            setFullStage(true);
                        } else if (phase == Phase.REVEAL) {
                            stageCards.show(stageContent, "auction");
                            setFullStage(false);
                        } else if (phase == Phase.NEGOTIATION) {
                            floatingChat.expand();
                        } else if (phase == Phase.AUCTION) {
                            floatingChat.collapse();
                            // 입찰할 때는 작품과 현재가가 보여야 한다 (#94)
                            scroll.close();
                        }
                        lastPhase = phase;
                    }
                }
                case Protocol.ITEMS -> info.updateItems(msg.intArg(0), msg.intArg(1), msg.intArg(2));
                case Protocol.DUEL_START -> onDuelStart(msg);
                case Protocol.DUEL_RESULT -> onDuelResult(msg);
                case Protocol.ITEM_RESULT -> {
                    info.showItemResult(msg.arg(0), msg.arg(1));
                    if (liarauction.common.Item.CERTIFICATE.name().equals(msg.arg(0))) {
                        scroll.unroll(currentTitle, msg.arg(1));
                    }
                }
                case Protocol.RUMOR -> info.showRumor(msg.arg(0));
                case Protocol.MISSION -> {
                    chat.addSystem(info.hasMission()
                            ? "지정된 사람이 나가서 히든 미션의 상대가 바뀌었습니다. 오른쪽 위에서 확인하세요 (나만 보임)"
                            : "히든 미션을 받았습니다. 오른쪽 위에서 확인하세요 (나만 보임)");
                    info.showMission(msg.arg(0));
                }
                case Protocol.DRAWING_VOTE_START -> drawing.beginVoting(msg.intArg(0));
                case Protocol.DRAWING_CANDIDATE -> drawing.addCandidate(msg.arg(0), new PixelDrawing(msg.arg(1)));
                case Protocol.DRAWING_RESULT -> {
                    drawing.showNotice(msg.arg(0));
                    chat.addSystem(msg.arg(0));
                }
                case Protocol.ROUND_DRAWING -> {
                    if (msg.intArg(0) != currentRound) {
                        throw new IllegalArgumentException("그림 라운드가 일치하지 않습니다");
                    }
                    PixelDrawing picture = new PixelDrawing(msg.arg(1));
                    roundDrawings.put(currentRound, picture);
                    auction.showDrawing(picture);
                }
                case Protocol.UPDATE_BID -> {
                    auction.updateBid(msg.arg(0), msg.intArg(1));
                    players.topBidder(msg.arg(0));
                    if (!Protocol.NONE.equals(msg.arg(0))) {
                        sounds.play(Sounds.Effect.BID);
                    }
                }
                case Protocol.BID_REJECT -> auction.showBidRejection(msg.arg(0));
                case Protocol.ROUND_END -> {
                    auction.showRoundEnd(msg.arg(0), msg.intArg(1));
                    sales.put(currentRound, new ResultBoard.Sale(msg.arg(0), msg.intArg(1)));
                    if (!Protocol.NONE.equals(msg.arg(0))) {
                        owners.put(currentRound, msg.arg(0));
                    }
                    if (msg.arg(0).equals(myName)) {
                        String[] art = roundArtworks.getOrDefault(currentRound, new String[] {"?", "?"});
                        addOwned(new OwnedArtworksWindow.Owned(currentRound, art[0], art[1], msg.intArg(1),
                                roundDrawings.get(currentRound)));
                    }
                    players.roundEnded(currentRound, msg.arg(0));
                    stamp.show(msg.arg(0), msg.intArg(1));
                    if (!Protocol.NONE.equals(msg.arg(0))) {
                        sounds.play(Sounds.Effect.GAVEL);
                    }
                }
                case Protocol.UPDATE_CASH -> {
                    status.setCash(msg.arg(0), msg.intArg(1));
                    if (myName.equals(msg.arg(0))) {
                        auction.setCash(msg.intArg(1));
                    }
                }
                case Protocol.PLAYER_LEFT -> {
                    status.removePlayer(msg.arg(0));
                    drawing.removeCandidate(msg.arg(0));
                    players.removePlayer(msg.arg(0));
                    playing.remove(msg.arg(0));
                    chat.addSystem(msg.arg(0) + " 님이 나갔습니다. 남은 사람끼리 계속합니다");
                }
                case Protocol.RESULT_PLAYER -> resultPlayers.add(ResultBoard.PlayerRow.from(msg));
                case Protocol.RESULT_ARTWORK -> resultArtworks.add(ResultBoard.ArtworkRow.from(msg));
                case Protocol.GAME_OVER -> {
                    stamp.clear();
                    status.stop();
                    status.setPhase(Phase.GAME_OVER, 0);
                    auction.setAuctionPhase(Phase.GAME_OVER, 0);
                    info.setPhase(Phase.GAME_OVER);
                    info.setDueling(false);
                    stealPicker.setVisible(false);
                    String winner = ResultBoard.winnerText(resultPlayers);
                    chat.addSystem("게임 종료, " + winner
                            + ". 결과를 보고 채팅할 수 있습니다. 다시 하려면 '대기실로'를 누르세요");
                    info.addLine(msg.arg(1));
                    if (resultBoard != null) {
                        stageContent.remove(resultBoard);
                    }
                    resultBoard = new ResultBoard(myName, List.copyOf(resultPlayers), List.copyOf(resultArtworks),
                            Map.copyOf(sales), Map.copyOf(roundDrawings));
                    stageContent.add(resultBoard, "result");
                    resultPlayers.clear();
                    resultArtworks.clear();
                    endBar.show(winner);
                    showResult(true);
                }
                case Protocol.ERROR -> chat.addSystem("오류: " + msg.arg(0));
                default -> System.err.println("[클라이언트] 처리하지 않은 메시지: " + msg);
            }
        } catch (IllegalArgumentException e) {
            System.err.println("[클라이언트] 메시지 처리 실패: " + msg + " (" + e.getMessage() + ")");
        }
    }

    /** 뺏기: 다른 사람이 가진 작품 목록을 보여 준다 */
    private void openStealPicker() {
        List<StealPicker.Target> targets = new ArrayList<>();
        for (Map.Entry<Integer, String> e : new java.util.TreeMap<>(owners).entrySet()) {
            String owner = e.getValue();
            if (owner.equals(myName) || !playing.contains(owner)) {
                continue;
            }
            String[] art = roundArtworks.getOrDefault(e.getKey(), new String[] {"?", "?"});
            ResultBoard.Sale sale = sales.get(e.getKey());
            targets.add(new StealPicker.Target(owner, e.getKey(), art[0], art[1], sale == null ? 0 : sale.price()));
        }
        stealPicker.open(targets);
    }

    private void onDuelStart(Message msg) {
        String attacker = msg.arg(2);
        String defender = msg.arg(3);
        boolean firstQuestion = !msg.arg(6).startsWith("비겼습니다");
        if (firstQuestion) {
            chat.addSystem("결투! " + attacker + "님이 " + defender + "님의 「" + msg.arg(5) + "」을(를) 걸고 도전합니다");
        }
        if (myName.equals(attacker) || myName.equals(defender)) {
            info.setDueling(true);
            stealPicker.setVisible(false);
        }
        duelWindow.start(msg);
    }

    private void onDuelResult(Message msg) {
        String winner = msg.arg(1);
        String attacker = msg.arg(2);
        String defender = msg.arg(3);
        int round = msg.intArg(4);
        chat.addSystem("[결투] " + msg.arg(5));
        duelWindow.finish(msg);
        players.duelEnded(winner, attacker, defender);
        if (myName.equals(attacker) || myName.equals(defender)) {
            info.setDueling(false);
        }
        if (!winner.equals(attacker)) {
            return;
        }
        // 작품이 공격한 사람에게 넘어감
        owners.put(round, attacker);
        players.artworkMoved(defender, attacker);
        if (myName.equals(defender)) {
            owned.removeIf(o -> o.round() == round);
            ownedWindow.setOwned(owned);
            info.setOwnedCount(owned.size());
        } else if (myName.equals(attacker)) {
            String[] art = roundArtworks.getOrDefault(round, new String[] {"?", "?"});
            ResultBoard.Sale sale = sales.get(round);
            addOwned(new OwnedArtworksWindow.Owned(round, art[0], art[1], sale == null ? 0 : sale.price(),
                    roundDrawings.get(round), true));
        }
    }

    /** 뺏기 대상 고르기 (테스트용) */
    StealPicker stealPicker() {
        return stealPicker;
    }

    /** 결투 창 (테스트용) */
    DuelWindow duelWindow() {
        return duelWindow;
    }

    /** 참가자 자리 (테스트용) */
    PlayerGallery gallery() {
        return players;
    }

    private void addOwned(OwnedArtworksWindow.Owned artwork) {
        owned.add(artwork);
        ownedWindow.setOwned(owned);
        info.setOwnedCount(owned.size());
    }

    /** 감정서 두루마리 (테스트용) */
    CertificateScroll certificateScroll() {
        return scroll;
    }

    /** 낙찰 도장 (테스트용) */
    RoundStamp stamp() {
        return stamp;
    }

    /** 정보 창 (테스트용) */
    InfoPanel info() {
        return info;
    }

    /** 보유 작품 창 (테스트용) */
    OwnedArtworksWindow ownedWindow() {
        return ownedWindow;
    }

    /** 결과 화면과 경매장(마지막 작품) 화면을 오간다 */
    private void toggleResult() {
        showResult(!showingResult);
    }

    private void showResult(boolean show) {
        if (resultBoard == null) {
            return;
        }
        showingResult = show;
        updateInfoVisible();
        stageCards.show(stageContent, show ? "result" : "auction");
        setFullStage(show);
        endBar.resultButton.setText(show ? "경매장 보기" : "결과 보기");
    }

    /** 지난 게임 결과 화면 (테스트용), 없으면 null */
    ResultBoard resultBoard() {
        return showingResult ? resultBoard : null;
    }

    /** 게임 종료 막대 (테스트용) */
    EndBar endBar() {
        return endBar;
    }

    /**
     * 게임이 끝난 뒤 위쪽에 나오는 막대 (#78). 결과를 보고 채팅하다가 원할 때 대기실로 가거나 방을 나간다.
     */
    static final class EndBar extends JPanel {
        private final javax.swing.JLabel label = new javax.swing.JLabel(" ");
        final javax.swing.JButton resultButton = new javax.swing.JButton("경매장 보기");
        final javax.swing.JButton returnButton = new javax.swing.JButton("대기실로");
        final javax.swing.JButton leaveButton = new javax.swing.JButton("방 나가기");

        EndBar(Consumer<Message> sender, Runnable showResult) {
            super(new BorderLayout(12, 0));
            Theme.card(this, null);
            label.setFont(Theme.TITLE.deriveFont(20f));
            label.setForeground(Theme.GOLD_LIGHT);
            resultButton.addActionListener(e -> showResult.run());
            returnButton.addActionListener(e -> {
                returnButton.setEnabled(false);
                sender.accept(Message.of(Protocol.REQ_RETURN_ROOM));
            });
            leaveButton.addActionListener(e -> {
                leaveButton.setEnabled(false);
                sender.accept(Message.of(Protocol.REQ_LEAVE_ROOM));
            });
            JPanel buttons = Theme.clear(new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0)));
            buttons.add(resultButton);
            buttons.add(returnButton);
            buttons.add(leaveButton);
            add(label, BorderLayout.CENTER);
            add(buttons, BorderLayout.EAST);
            setVisible(false);
        }

        void show(String winnerText) {
            label.setText("게임 종료 · " + winnerText);
            returnButton.setEnabled(true);
            leaveButton.setEnabled(true);
            setVisible(true);
            revalidate();
        }
    }
}
