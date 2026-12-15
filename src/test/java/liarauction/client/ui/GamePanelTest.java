package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.List;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import liarauction.common.GameConfig;
import liarauction.common.Message;
import liarauction.common.Protocol;
import org.junit.jupiter.api.Test;

class GamePanelTest {

    @Test
    void startsFullScreenRevealForEachRoundAndClearsItWhenGameStops() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(message -> { });
            game.setSize(960, 720);
            game.doLayout();

            JLayeredPane layers = find(game, JLayeredPane.class);
            layers.doLayout();
            FullScreenReveal reveal = find(game, FullScreenReveal.class);
            assertEquals(layers.getSize(), reveal.getSize());

            game.startGame("alice", List.of("alice", "bob"), GameConfig.START_CASH, 8);
            game.handle(Message.of(Protocol.START_ROUND, 1, "달빛 아래 항구", "서하린", 100));
            assertTrue(reveal.isActive());
            game.handle(Message.of(Protocol.START_ROUND, 2, "비 내리는 거리", "정이안", 100));
            assertTrue(reveal.isActive());

            game.stop();
            assertFalse(reveal.isActive());
        });
    }

    private static <T extends Component> T find(Container parent, Class<T> type) {
        for (Component component : parent.getComponents()) {
            if (type.isInstance(component)) {
                return type.cast(component);
            }
            if (component instanceof Container nested) {
                T result = find(nested, type);
                if (result != null) {
                    return result;
                }
            }
        }
        throw new AssertionError("Component not found: " + type.getName());
    }
}
