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
    /** 작품 정보 글자 칸 너비 */
    static final int DETAILS_WIDTH = 280;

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

        JPanel card = new JPanel(new BorderLayout(12, 0));
        card.setBackground(Theme.CARD);
        card.setBorder(Theme.frameBorder());
        // 그림이 글자에 밀려 작아지지 않게, 글자는 그림 오른쪽에 둔다
        JPanel details = new JPanel(new GridLayout(6, 1, 4, 4));
        details.setBackground(Theme.CARD);
        details.setPreferredSize(new java.awt.Dimension(DETAILS_WIDTH, 0));
        details.add(titleLabel);
        details.add(artistLabel);
        details.add(priceLabel);
        details.add(bidderLabel);
        details.add(timeLabel);
        details.add(noticeLabel);
        card.add(artworkCanvas, BorderLayout.CENTER);
        card.add(details, BorderLayout.EAST);
        add(card, BorderLayout.CENTER);

        JPanel buttons = Theme.clear(new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 6)));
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
        bidderLabel.setText("최고 입찰자: -");
        timeLabel.setText("남은 시간: -");
        noticeLabel.setText(" ");
        setBiddingEnabled(false);
    }

    /** {@code UPDATE_BID} */
    public void updateBid(String bidder, int price) {
        priceLabel.setText("현재가: " + GameConfig.money(price));
        bidderLabel.setText("최고 입찰자: " + bidder);
        noticeLabel.setText(" ");
    }

    public void showDrawing(PixelDrawing drawing) {
        artworkCanvas.showDrawing(drawing);
    }

    /** {@code PHASE} */
    public void setAuctionPhase(Phase phase, int secondsRemaining) {
        timeLabel.setText("남은 시간: " + secondsRemaining + "초");
        setBiddingEnabled(phase == Phase.AUCTION);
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

    /** 작품 그림 칸 (테스트용) */
    ArtworkCanvas artworkCanvas() {
        return artworkCanvas;
    }

    /** {@code ROUND_END} */
    public void showRoundEnd(String winner, int price) {
        showNotice(Protocol.NONE.equals(winner) ? "유찰" : winner + " 낙찰 (" + GameConfig.money(price) + ")");
        setBiddingEnabled(false);
    }

    public void clear() {
        artworkCanvas.clear();
        titleLabel.setText("-");
        artistLabel.setText("-");
        priceLabel.setText("현재가: -");
        bidderLabel.setText("최고 입찰자: -");
        timeLabel.setText("남은 시간: -");
        noticeLabel.setText(" ");
        setBiddingEnabled(false);
    }

    private void setBiddingEnabled(boolean enabled) {
        bidButtons.values().forEach(button -> button.setEnabled(enabled));
    }
}
