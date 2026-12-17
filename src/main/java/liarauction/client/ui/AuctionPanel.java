package liarauction.client.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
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
    /** 입찰 버튼 줄 (게임 화면에서는 경매장 장면 밖, 아래에 둔다) */
    private final JPanel buttons;
    /** 작품 정보 글자 칸 너비 */
    static final int DETAILS_WIDTH = 280;
    /** 작품 정보 글자 칸 (제목, 작가, 현재가 …) */
    private final JPanel details;

    public AuctionPanel(Consumer<Message> sender) {
        super(new BorderLayout(8, 8));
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
        JPanel card = Theme.clear(new JPanel(new BorderLayout(18, 0)));
        // 그림이 글자에 밀려 작아지지 않게, 글자는 그림 오른쪽에 둔다
        details = Theme.clear(new JPanel(new GridLayout(6, 1, 4, 4)));
        details.setPreferredSize(new java.awt.Dimension(DETAILS_WIDTH, 0));
        details.add(titleLabel);
        details.add(artistLabel);
        details.add(priceLabel);
        details.add(bidderLabel);
        details.add(timeLabel);
        details.add(noticeLabel);
        card.add(framed(artworkCanvas), BorderLayout.CENTER);
        card.add(details, BorderLayout.EAST);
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
        bidderLabel.setText("최고 입찰자: -");
        timeLabel.setText("남은 시간: -");
        noticeLabel.setText(" ");
        auctionPhase = false;
        refreshBidButtons();
    }

    /** {@code UPDATE_BID} */
    public void updateBid(String bidder, int price) {
        currentPrice = price;
        priceLabel.setText("현재가: " + GameConfig.money(price));
        bidderLabel.setText("최고 입찰자: " + (Protocol.NONE.equals(bidder) ? "-" : bidder));
        noticeLabel.setText(" ");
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
        refreshBidButtons();
    }

    /** {@code BID_REJECT} 등 안내 문구 */
    public void showNotice(String text) {
        // 좁은 칸에서도 잘리지 않게 줄바꿈
        noticeLabel.setText(text == null || text.isBlank() ? " "
                : "<html><div style='text-align:center'>" + escape(text) + "</div></html>");
    }

    void showBidRejection(String reason) {
        showNotice(bidRejectionText(reason));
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
                int pw = Math.max(0, Math.min(w, h * 4 / 3));
                int ph = pw * 3 / 4;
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
        refreshBidButtons();
    }

    public void clear() {
        artworkCanvas.clear();
        titleLabel.setText("-");
        artistLabel.setText("-");
        priceLabel.setText("현재가: -");
        currentPrice = 0;
        bidderLabel.setText("최고 입찰자: -");
        timeLabel.setText("남은 시간: -");
        noticeLabel.setText(" ");
        auctionPhase = false;
        refreshBidButtons();
    }

    private void refreshBidButtons() {
        bidButtons.forEach((increment, button) ->
                button.setEnabled(auctionPhase && currentPrice <= currentCash
                        && increment <= currentCash - currentPrice));
    }
}
