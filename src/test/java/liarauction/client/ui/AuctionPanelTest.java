package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import liarauction.common.Message;
import liarauction.common.ArtworkCatalog;
import liarauction.common.Phase;
import liarauction.common.Protocol;
import org.junit.jupiter.api.Test;

class AuctionPanelTest {

    @Test
    void catalogArtworksRenderDistinctImagesAndClear() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ArtworkCanvas canvas = new ArtworkCanvas();
            canvas.setSize(240, 180);
            Set<Integer> images = new HashSet<>();
            for (ArtworkCatalog.Entry artwork : ArtworkCatalog.ENTRIES) {
                canvas.showArtwork(artwork.title(), artwork.artist());
                BufferedImage image = new BufferedImage(240, 180, BufferedImage.TYPE_INT_ARGB);
                var graphics = image.createGraphics();
                try {
                    canvas.paint(graphics);
                } finally {
                    graphics.dispose();
                }
                int[] pixels = image.getRGB(0, 0, 240, 180, null, 0, 240);
                assertTrue(Arrays.stream(pixels).anyMatch(pixel -> pixel != 0));
                images.add(Arrays.hashCode(pixels));
            }
            assertEquals(16, images.size());
            canvas.clear();
            BufferedImage cleared = new BufferedImage(240, 180, BufferedImage.TYPE_INT_ARGB);
            var graphics = cleared.createGraphics();
            try {
                canvas.paint(graphics);
            } finally {
                graphics.dispose();
            }
            assertEquals(0, cleared.getRGB(120, 90));
        });
    }

    @Test
    void showsArtworkPriceBidderAndTimeAndOnlyEnablesBidsDuringAuction() throws Exception {
        AtomicReference<Message> sent = new AtomicReference<>();
        AuctionPanel[] panelRef = new AuctionPanel[1];

        SwingUtilities.invokeAndWait(() -> {
            AuctionPanel panel = new AuctionPanel(sent::set);
            panel.setCash(160);
            panel.showArtwork("별이 빛나는 밤", "고흐", 100);
            panel.updateBid("alice", 150);
            panel.setAuctionPhase(Phase.REVEAL, 3);
            panelRef[0] = panel;
        });

        SwingUtilities.invokeAndWait(() -> {
            List<JLabel> labels = new ArrayList<>();
            List<JButton> buttons = new ArrayList<>();
            collectComponents(panelRef[0], labels, buttons);

            assertTrue(labels.stream().anyMatch(label -> label.getText().contains("별이 빛나는 밤")));
            assertTrue(labels.stream().anyMatch(label -> label.getText().contains("현재가: 150")));
            assertTrue(labels.stream().anyMatch(label -> label.getText().contains("alice")));
            assertTrue(labels.stream().anyMatch(label -> label.getText().contains("3초")));
            assertTrue(buttons.stream().noneMatch(JButton::isEnabled));

            panelRef[0].setAuctionPhase(Phase.AUCTION, 12);
            JButton bidButton = buttons.stream()
                    .filter(button -> button.getText().equals("+50"))
                    .findFirst()
                    .orElseThrow();
            assertFalse(bidButton.isEnabled(), "+50 would exceed the available cash");
            JButton affordableButton = buttons.stream()
                    .filter(button -> button.getText().equals("+10"))
                    .findFirst()
                    .orElseThrow();
            assertTrue(affordableButton.isEnabled());
            panelRef[0].setCash(200);
            assertTrue(bidButton.isEnabled());
            bidButton.doClick();
            assertEquals(Message.of(Protocol.REQ_BID, 50), sent.get());

            panelRef[0].showRoundEnd("alice", 150);
            assertFalse(bidButton.isEnabled());
        });
    }

    @Test
    void translatesBidRejectionCodesToKoreanGuidance() {
        assertEquals("현금이 부족합니다.", AuctionPanel.bidRejectionText("INSUFFICIENT_CASH"));
        assertEquals("입찰 금액이 올바르지 않습니다.", AuctionPanel.bidRejectionText("INVALID_INCREMENT"));
        assertEquals("지금은 입찰할 수 없습니다.", AuctionPanel.bidRejectionText("INVALID_PHASE"));
        assertEquals("입찰할 수 없습니다.", AuctionPanel.bidRejectionText("UNRECOGNIZED_REASON"));
    }

    @Test
    void trimsBlackPhotoEdgesButKeepsDarkPaintings() {
        BufferedImage photo = new BufferedImage(120, 90, BufferedImage.TYPE_INT_RGB);
        var g = photo.createGraphics();
        g.setColor(new java.awt.Color(0xC8, 0xA0, 0x60));
        g.fillRect(6, 3, 120 - 6 - 4, 90 - 3 - 5);
        g.dispose();
        BufferedImage trimmed = ArtworkCanvas.trimDarkEdges(photo);
        assertEquals(120 - 7 - 5, trimmed.getWidth());
        assertEquals(90 - 4 - 6, trimmed.getHeight());

        BufferedImage night = new BufferedImage(120, 90, BufferedImage.TYPE_INT_RGB);
        assertEquals(120 - 2 * (120 / 12 + 1), ArtworkCanvas.trimDarkEdges(night).getWidth(), "아주 어두운 그림도 양쪽 1/12까지만 자른다");
    }

    @Test
    void frameFollowsThePaintingShape() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AuctionPanel panel = new AuctionPanel(m -> { });
            panel.setSize(900, 400);
            for (ArtworkCatalog.Entry e : ArtworkCatalog.ENTRIES) {
                panel.showArtwork(e.title(), e.artist(), 100);
                layoutAll(panel);
                ArtworkCanvas canvas = panel.artworkCanvas();
                double shown = canvas.getWidth() / (double) canvas.getHeight();
                assertEquals(canvas.aspect(), shown, 0.03, e.title());
            }
        });
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container k) {
                layoutAll(k);
            }
        }
    }

    @Test
    void anotherBidDoesNotEraseTheRejectionAtOnce() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AuctionPanel panel = new AuctionPanel(m -> { });
            panel.showArtwork("작품", "작가", 100);
            panel.setAuctionPhase(Phase.AUCTION, 20);
            panel.showBidRejection("INSUFFICIENT_CASH");
            panel.updateBid("alice", 150);
            assertTrue(hasText(panel, "현금이 부족합니다."), "다른 사람이 입찰해도 잠깐 남는다");
            panel.showRoundEnd("alice", 150);
            assertFalse(hasText(panel, "현금이 부족합니다."));
            assertTrue(hasText(panel, "alice 낙찰"));
            panel.showArtwork("작품 2", "작가", 100);
            assertFalse(hasText(panel, "alice 낙찰"));
        });
    }

    private static boolean hasText(AuctionPanel panel, String text) {
        List<JLabel> labels = new ArrayList<>();
        collectComponents(panel, labels, new ArrayList<>());
        return labels.stream().anyMatch(label -> label.getText().contains(text));
    }

    private static void collectComponents(
            Container parent, List<JLabel> labels, List<JButton> buttons) {
        for (Component component : parent.getComponents()) {
            if (component instanceof JLabel label) {
                labels.add(label);
            } else if (component instanceof JButton button) {
                buttons.add(button);
            } else if (component instanceof Container container) {
                collectComponents(container, labels, buttons);
            }
        }
    }
}
