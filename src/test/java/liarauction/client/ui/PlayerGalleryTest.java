package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class PlayerGalleryTest {

    @Test
    void showsDistinctAnimalCharactersAndKeepsEachPlayersStyleAfterDeparture() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PlayerGallery gallery = new PlayerGallery();
            List<String> players = List.of("alice", "bob", "carol", "david", "erin", "frank");
            gallery.startGame("alice", players);
            gallery.setSize(600, 120);

            Set<Integer> images = new HashSet<>();
            for (String player : players) {
                images.add(render(findSeat(cardFor(gallery, player))));
            }
            assertEquals(6, images.size());

            int frankImage = render(findSeat(cardFor(gallery, "frank")));
            gallery.removePlayer("bob");
            assertEquals(frankImage, render(findSeat(cardFor(gallery, "frank"))));
        });
    }

    @Test
    void duelLoserIsSadOnlyForAMoment() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            long[] now = {0};
            PlayerGallery gallery = new PlayerGallery(() -> now[0]);
            gallery.startGame("a", List.of("a", "b", "c"));
            gallery.duelEnded("b", "a", "b");
            assertEquals(PlayerGallery.Mood.HAPPY, gallery.moodOf("b"));
            assertEquals(PlayerGallery.Mood.SAD, gallery.moodOf("a"));
            assertEquals(PlayerGallery.Mood.CALM, gallery.moodOf("c"));
            now[0] = PlayerGallery.REACTION;
            gallery.tickReaction();
            assertEquals(PlayerGallery.Mood.CALM, gallery.moodOf("a"));

            gallery.duelEnded("NONE", "a", "b");
            assertEquals(PlayerGallery.Mood.CALM, gallery.moodOf("a"), "취소된 결투에는 반응이 없다");
        });
    }

    private static Container cardFor(PlayerGallery gallery, String player) {
        for (Component component : gallery.getComponents()) {
            if (component instanceof Container card
                    && findLabel(card).getText().startsWith(player + " ")) {
                return card;
            }
        }
        throw new AssertionError("Player card not found: " + player);
    }

    private static JLabel findLabel(Container parent) {
        for (Component component : parent.getComponents()) {
            if (component instanceof JLabel label) {
                return label;
            }
        }
        throw new AssertionError("Player name label not found");
    }

    private static PlayerGallery.AnimalSeat findSeat(Container parent) {
        for (Component component : parent.getComponents()) {
            if (component instanceof PlayerGallery.AnimalSeat seat) {
                return seat;
            }
            if (component instanceof Container nested) {
                return findSeat(nested);
            }
        }
        throw new AssertionError("Animal character not found");
    }

    private static int render(PlayerGallery.AnimalSeat seat) {
        seat.setSize(80, 96);
        BufferedImage image = new BufferedImage(80, 96, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try {
            seat.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return java.util.Arrays.hashCode(image.getRGB(0, 0, 80, 96, null, 0, 80));
    }
}
