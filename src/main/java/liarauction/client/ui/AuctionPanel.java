package liarauction.client.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import liarauction.common.GameConfig;
import liarauction.common.Message;
import liarauction.common.PixelDrawing;
import liarauction.common.Phase;
import liarauction.common.Protocol;

/**
 * 파트 A 화면: 작품 카드, 현재가, 최고 입찰자, 입찰 버튼.
 */
public final class AuctionPanel extends JPanel {

    private final JLabel titleLabel = new JLabel("-", SwingConstants.CENTER);
    private final JLabel artistLabel = new JLabel("-", SwingConstants.CENTER);
    private final JLabel priceLabel = new JLabel("현재가: -", SwingConstants.CENTER);
    private final JLabel bidderLabel = new JLabel("최고 입찰자: -", SwingConstants.CENTER);
    private final JLabel timeLabel = new JLabel("남은 시간: -", SwingConstants.CENTER);
    private final JLabel noticeLabel = new JLabel(" ", SwingConstants.CENTER);
    private final ArtworkCanvas artworkCanvas = new ArtworkCanvas();
    private final Map<Integer, JButton> bidButtons = new LinkedHashMap<>();
    private int currentPrice;
    private int currentCash;
    private boolean auctionPhase;
    private String myName = "";
    private String topBidder = "";
    /** 마감 5초 전부터 작품 위에 크게 (#99) */
    private static final int LAST_SECONDS = GameConfig.BID_IDLE_SECONDS;
    private static final Color ALERT = new Color(0xFF, 0x5A, 0x4A);
    private final BidCountdown countdown = new BidCountdown(System::nanoTime);
    private final Timer countdownTimer = new Timer(100, e -> tickCountdown());
    private int shownSeconds = -1;
    /** 거부 문구를 다른 사람의 입찰이 바로 지우지 않게 잠깐 남긴다 (#14) */
    private static final int REJECTION_MILLIS = 2_000;
    private final Timer rejectionTimer = new Timer(REJECTION_MILLIS, e -> showNotice(null));
    private Runnable onLastSecond = () -> { };
    /** 현재가가 바뀌면 잠깐 밝게 */
    private static final long FLASH = 700_000_000L;
    private long flashStarted;
    private final Timer flashTimer = new Timer(40, e -> tickFlash());
    /** 입찰 버튼 줄 (게임 화면에서는 경매장 장면 밖, 아래에 둔다) */
    private final JPanel buttons;
    /** 작품 정보 글자 칸 너비 */
    static final int DETAILS_WIDTH = 280;
    /** 작품 정보 글자 칸 (제목, 작가, 현재가 …) */
    private final JPanel details;

    public AuctionPanel(Consumer<Message> sender) {
        super(new BorderLayout(8, 8));
        rejectionTimer.setRepeats(false);
        Objects.requireNonNull(sender, "sender");
        Theme.clear(this);

        // 테마 (#37): 작품 카드는 금박 액자, 제목은 명조, 현재가는 밝은 금색
        titleLabel.setFont(Theme.ARTWORK);
        titleLabel.setForeground(Theme.GOLD_LIGHT);
        artistLabel.setFont(Theme.BODY.deriveFont(16f));
        artistLabel.setForeground(Theme.TEXT_DIM);
        priceLabel.setFont(Theme.NUMBER);
        priceLabel.setForeground(Theme.GOLD);
        bidderLabel.setForeground(Theme.TEXT);
        timeLabel.setForeground(Theme.TEXT_DIM);
        noticeLabel.setForeground(Theme.GOLD_LIGHT);
        noticeLabel.setFont(Theme.BOLD.deriveFont(16f));

        // 경매장 벽에 걸린 모습 (#76): 금박 액자는 그림에만 두르고, 글자는 벽 위에 바로 (어두운 판 없이)
        // 글자는 그림 오른쪽, 창이 좁으면 그림 아래 (#95)
        details = Theme.clear(new JPanel(new RowsLayout()));
        details.add(titleLabel);
        details.add(artistLabel);
        details.add(priceLabel);
        details.add(bidderLabel);
        details.add(timeLabel);
        details.add(noticeLabel);
        JPanel frame = framed(artworkCanvas);
        JPanel card = Theme.clear(new JPanel(new CardLayout(frame)));
        card.add(frame);
        card.add(details);
        add(card, BorderLayout.CENTER);

        buttons = Theme.clear(new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 6)));
        for (int inc : GameConfig.BID_INCREMENTS) {
            JButton b = new JButton("+" + inc);
            b.addActionListener(e -> sender.accept(Message.of(Protocol.REQ_BID, inc)));
            b.setEnabled(false);
            bidButtons.put(inc, b);
            buttons.add(b);
        }
        add(buttons, BorderLayout.SOUTH);
    }

    /** {@code START_ROUND} */
    public void showArtwork(String title, String artist, int startPrice) {
        artworkCanvas.showArtwork(title, artist);
        titleLabel.setText(title);
        artistLabel.setText(artist);
        priceLabel.setText("현재가: " + GameConfig.money(startPrice));
        currentPrice = startPrice;
        topBidder = "";
        stopCountdown();
        bidderLabel.setText("최고 입찰자: -");
        timeLabel.setText("남은 시간: -");
        showNotice(null);
        auctionPhase = false;
        refreshBidButtons();
    }

    /** {@code UPDATE_BID} */
    public void updateBid(String bidder, int price) {
        currentPrice = price;
        topBidder = bidder;
        priceLabel.setText("현재가: " + GameConfig.money(price));
        bidderLabel.setText("최고 입찰자: " + (Protocol.NONE.equals(bidder) ? "-" : bidder));
        if (!rejectionTimer.isRunning()) {
            noticeLabel.setText(" ");
        }
        if (Protocol.NONE.equals(bidder)) {
            countdown.bidCancelled();
        } else {
            countdown.bid();
        }
        flashStarted = System.nanoTime();
        flashTimer.restart();
        tickFlash();
        tickCountdown();
        refreshBidButtons();
    }

    /** 마감 5초 전부터 1초마다 불린다 (효과음) */
    void setOnLastSecond(Runnable action) {
        onLastSecond = action;
    }

    private void tickFlash() {
        double t = Math.min(1, (System.nanoTime() - flashStarted) / (double) FLASH);
        priceLabel.setForeground(mix(Color.WHITE, Theme.GOLD, t));
        if (t >= 1) {
            flashTimer.stop();
        }
    }

    private static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    private void tickCountdown() {
        int left = countdown.secondsLeft();
        int show = left >= 1 && left <= LAST_SECONDS ? left : -1;
        if (show != shownSeconds) {
            shownSeconds = show;
            if (show > 0) {
                onLastSecond.run();
            }
            repaint();
        }
    }

    private void stopCountdown() {
        countdown.stop();
        countdownTimer.stop();
        shownSeconds = -1;
        repaint();
    }

    /** 작품 위에 크게 보이는 마감 초 (테스트용), 안 보이면 -1 */
    int shownSeconds() {
        return shownSeconds;
    }

    /** 마감 5초: 액자 오른쪽 위에 빨간 숫자, 아래에 왜 끝나는지 */
    @Override
    public void paint(Graphics g0) {
        super.paint(g0);
        if (shownSeconds < 1 || artworkCanvas.getWidth() <= 0) {
            return;
        }
        Rectangle art = SwingUtilities.convertRectangle(artworkCanvas.getParent(), artworkCanvas.getBounds(), this);
        Graphics2D g = (Graphics2D) g0.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            // 창이 좁아 그림이 작으면 같이 줄여서 그림을 너무 가리지 않게
            int d = Math.max(30, Math.min(84, art.height / 3));
            int gap = Math.min(8, d / 6);
            int x = art.x + art.width - d - gap;
            int y = art.y + gap;
            g.setColor(new Color(0x16, 0x10, 0x0E, 225));
            g.fillOval(x, y, d, d);
            g.setColor(ALERT);
            g.setStroke(new BasicStroke(d < 50 ? 2.5f : 4f));
            g.drawOval(x, y, d, d);
            g.setFont(Theme.NUMBER.deriveFont(java.awt.Font.BOLD, d * 0.62f));
            FontMetrics m = g.getFontMetrics();
            String number = String.valueOf(shownSeconds);
            g.drawString(number, x + (d - m.stringWidth(number)) / 2, y + (d - m.getHeight()) / 2 + m.getAscent());

            String why = countdown.idleFirst() ? "추가 입찰이 없으면 낙찰" : "곧 경매가 끝납니다";
            g.setFont(Theme.BOLD.deriveFont(Math.max(11f, Math.min(15f, art.width / 14f))));
            m = g.getFontMetrics();
            int w = m.stringWidth(why) + 22;
            int h = m.getHeight() + 8;
            int px = art.x + (art.width - w) / 2;
            int py = art.y + art.height - h - gap;
            g.setColor(new Color(0x16, 0x10, 0x0E, 225));
            g.fillRoundRect(px, py, w, h, h, h);
            g.setColor(ALERT);
            g.drawString(why, px + 11, py + 4 + m.getAscent());
        } finally {
            g.dispose();
        }
    }

    /** 내가 최고 입찰자면 입찰 버튼을 끈다 */
    void setMyName(String myName) {
        this.myName = myName;
        refreshBidButtons();
    }

    public void setCash(int cash) {
        currentCash = cash;
        refreshBidButtons();
    }

    public void showDrawing(PixelDrawing drawing) {
        artworkCanvas.showDrawing(drawing);
    }

    /** {@code PHASE} */
    public void setAuctionPhase(Phase phase, int secondsRemaining) {
        timeLabel.setText("남은 시간: " + secondsRemaining + "초");
        auctionPhase = phase == Phase.AUCTION;
        if (auctionPhase) {
            countdown.auction(secondsRemaining);
            countdownTimer.start();
            tickCountdown();
        } else {
            stopCountdown();
        }
        refreshBidButtons();
    }

    /** {@code BID_REJECT} 등 안내 문구 */
    public void showNotice(String text) {
        rejectionTimer.stop();
        // 좁은 칸에서도 잘리지 않게 줄바꿈
        noticeLabel.setText(text == null || text.isBlank() ? " "
                : "<html><div style='text-align:center'>" + escape(text) + "</div></html>");
    }

    void showBidRejection(String reason) {
        showNotice(bidRejectionText(reason));
        rejectionTimer.restart();
    }

    static String bidRejectionText(String reason) {
        if (reason == null) {
            return "입찰할 수 없습니다.";
        }
        return switch (reason) {
            case "INSUFFICIENT_CASH" -> "현금이 부족합니다.";
            case "INVALID_INCREMENT" -> "입찰 금액이 올바르지 않습니다.";
            case "INVALID_PHASE" -> "지금은 입찰할 수 없습니다.";
            case "AUCTION_CLOSED" -> "입찰이 마감되었습니다.";
            case "PRICE_OVERFLOW" -> "입찰 금액이 너무 큽니다.";
            case "ALREADY_HIGHEST" -> "이미 최고 입찰자입니다.";
            case "UNKNOWN_PLAYER" -> "참가자 정보를 확인할 수 없어 입찰할 수 없습니다.";
            default -> "입찰할 수 없습니다.";
        };
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** 입찰 버튼 줄. 게임 화면이 장면 아래로 옮겨 붙인다 (#76) */
    JPanel bidBar() {
        return buttons;
    }

    /**
     * 그림과 글자 칸 자리 (#95). 보통은 글자가 그림 오른쪽이고, 창이 좁아 그렇게 하면 그림이 많이 작아질 때만
     * 글자를 그림 아래로 내린다. 남은 시간은 위쪽 상태줄에도 있으므로 아래로 내릴 때는 뺀다.
     */
    private final class CardLayout implements java.awt.LayoutManager {
        private static final int GAP = 18;
        private final JPanel frame;

        CardLayout(JPanel frame) {
            this.frame = frame;
        }

        @Override
        public void layoutContainer(java.awt.Container parent) {
            int w = parent.getWidth();
            int h = parent.getHeight();
            int beside = Math.min(w - DETAILS_WIDTH - GAP, h * 4 / 3);
            int above = Math.min(w, (h - LOW_DETAILS_HEIGHT) * 4 / 3);
            boolean low = above > beside * 1.25;
            timeLabel.setVisible(!low);
            if (low) {
                int top = Math.max(0, h - LOW_DETAILS_HEIGHT);
                frame.setBounds(0, 0, w, top);
                details.setBounds(0, top, w, h - top);
            } else {
                int left = Math.max(0, w - DETAILS_WIDTH - GAP);
                frame.setBounds(0, 0, left, h);
                details.setBounds(w - DETAILS_WIDTH, 0, DETAILS_WIDTH, h);
            }
            fitTitle(details.getWidth(), low ? LOW_TITLE_SIZE : Theme.ARTWORK.getSize());
        }

        @Override
        public java.awt.Dimension preferredLayoutSize(java.awt.Container parent) {
            java.awt.Dimension art = frame.getPreferredSize();
            return new java.awt.Dimension(art.width + GAP + DETAILS_WIDTH, art.height);
        }

        @Override
        public java.awt.Dimension minimumLayoutSize(java.awt.Container parent) {
            return frame.getMinimumSize();
        }

        @Override
        public void addLayoutComponent(String name, java.awt.Component comp) {
        }

        @Override
        public void removeLayoutComponent(java.awt.Component comp) {
        }
    }

    /** 글자 줄을 위에서 아래로: 줄마다 글자 높이만큼 주고 남는 높이는 똑같이 나눈다. 숨긴 줄은 건너뛴다 */
    private static final class RowsLayout implements java.awt.LayoutManager {
        @Override
        public void layoutContainer(java.awt.Container parent) {
            int rows = 0;
            int used = 0;
            for (java.awt.Component c : parent.getComponents()) {
                if (c.isVisible()) {
                    rows++;
                    used += c.getPreferredSize().height;
                }
            }
            if (rows == 0) {
                return;
            }
            double extra = (parent.getHeight() - used) / (double) rows;
            double y = 0;
            for (java.awt.Component c : parent.getComponents()) {
                if (c.isVisible()) {
                    double h = Math.max(0, c.getPreferredSize().height + extra);
                    c.setBounds(0, (int) y, parent.getWidth(), (int) h);
                    y += h;
                }
            }
        }

        @Override
        public java.awt.Dimension preferredLayoutSize(java.awt.Container parent) {
            return new java.awt.Dimension(DETAILS_WIDTH, LOW_DETAILS_HEIGHT);
        }

        @Override
        public java.awt.Dimension minimumLayoutSize(java.awt.Container parent) {
            return new java.awt.Dimension(0, 0);
        }

        @Override
        public void addLayoutComponent(String name, java.awt.Component comp) {
        }

        @Override
        public void removeLayoutComponent(java.awt.Component comp) {
        }
    }

    /** 글자를 그림 아래로 내렸을 때의 칸 높이와 제목 크기 */
    private static final int LOW_DETAILS_HEIGHT = 134;
    private static final int LOW_TITLE_SIZE = 22;
    private static final int MIN_TITLE_SIZE = 15;

    /** 긴 제목이 잘리지 않게 칸 너비에 맞춰 글자를 줄인다 */
    private void fitTitle(int width, int size) {
        java.awt.Font font = Theme.ARTWORK.deriveFont((float) size);
        while (size > MIN_TITLE_SIZE && titleLabel.getFontMetrics(font).stringWidth(titleLabel.getText()) > width) {
            font = Theme.ARTWORK.deriveFont((float) --size);
        }
        if (!font.equals(titleLabel.getFont())) {
            titleLabel.setFont(font);
        }
    }

    /** 그림 비율(4:3)에 딱 맞는 금박 액자, 남는 자리 가운데에 */
    private static JPanel framed(ArtworkCanvas canvas) {
        JPanel frame = new JPanel(new BorderLayout());
        frame.setBackground(Theme.CARD);
        frame.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(Theme.GOLD_DIM, 2),
                javax.swing.BorderFactory.createCompoundBorder(
                        javax.swing.BorderFactory.createLineBorder(Theme.GOLD, 4),
                        javax.swing.BorderFactory.createLineBorder(Theme.GOLD_DIM, 1))));
        frame.add(canvas, BorderLayout.CENTER);
        JPanel holder = Theme.clear(new JPanel(null));
        holder.setLayout(new java.awt.LayoutManager() {
            @Override
            public void layoutContainer(java.awt.Container parent) {
                java.awt.Insets in = frame.getInsets();
                int extraW = in.left + in.right;
                int extraH = in.top + in.bottom;
                int w = parent.getWidth() - extraW;
                int h = parent.getHeight() - extraH;
                // 액자를 그림 비율에 맞춰 양옆·위아래에 검은 여백이 생기지 않게 (#114)
                double aspect = canvas.aspect();
                int pw = (int) Math.max(0, Math.min(w, Math.round(h * aspect)));
                int ph = (int) Math.round(pw / aspect);
                frame.setBounds((parent.getWidth() - pw - extraW) / 2, (parent.getHeight() - ph - extraH) / 2,
                        pw + extraW, ph + extraH);
            }

            @Override
            public java.awt.Dimension preferredLayoutSize(java.awt.Container parent) {
                return new java.awt.Dimension(320, 240);
            }

            @Override
            public java.awt.Dimension minimumLayoutSize(java.awt.Container parent) {
                return new java.awt.Dimension(120, 90);
            }

            @Override
            public void addLayoutComponent(String name, java.awt.Component comp) {
            }

            @Override
            public void removeLayoutComponent(java.awt.Component comp) {
            }
        });
        holder.add(frame);
        return holder;
    }

    /** 작품 정보 글자 칸. 감정서 두루마리를 그림 대신 이 자리에 펼친다 (#94) */
    JPanel details() {
        return details;
    }

    /** 작품 그림 칸 (테스트용) */
    ArtworkCanvas artworkCanvas() {
        return artworkCanvas;
    }

    /** {@code ROUND_END} */
    public void showRoundEnd(String winner, int price) {
        showNotice(Protocol.NONE.equals(winner) ? "유찰" : winner + " 낙찰 (" + GameConfig.money(price) + ")");
        auctionPhase = false;
        stopCountdown();
        refreshBidButtons();
    }

    public void clear() {
        artworkCanvas.clear();
        titleLabel.setText("-");
        artistLabel.setText("-");
        priceLabel.setText("현재가: -");
        currentPrice = 0;
        topBidder = "";
        stopCountdown();
        bidderLabel.setText("최고 입찰자: -");
        timeLabel.setText("남은 시간: -");
        showNotice(null);
        auctionPhase = false;
        refreshBidButtons();
    }

    private void refreshBidButtons() {
        bidButtons.forEach((increment, button) ->
                button.setEnabled(auctionPhase && !myName.equals(topBidder) && currentPrice <= currentCash
                        && increment <= currentCash - currentPrice));
    }
}
