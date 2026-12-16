package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Insets;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.AbstractButton;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import liarauction.common.Message;
import liarauction.common.PixelDrawing;
import liarauction.common.Protocol;
import org.junit.jupiter.api.Test;

class DrawingPanelTest {
    @Test
    void submitsDrawnPixelsAndVotesForSelectedCandidate() throws Exception {
        AtomicReference<Message> sent = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            DrawingPanel panel = new DrawingPanel(sent::set);
            panel.beginDrawing();
            AbstractButton eraser = button(panel, "지우개");
            int iconWidth = eraser.getIcon() == null ? 0
                    : eraser.getIcon().getIconWidth() + eraser.getIconTextGap();
            Insets insets = eraser.getInsets();
            int textWidth = eraser.getFontMetrics(eraser.getFont()).stringWidth("지우개");
            assertTrue(eraser.getPreferredSize().width >= textWidth + iconWidth
                    + insets.left + insets.right + 8);

            PixelCanvas canvas = find(panel, PixelCanvas.class);
            canvas.setSize(256, 256);
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0, 0, 5, 5, 1, false));
            button(panel, "그림 제출").doClick();
            assertEquals(Message.of(Protocol.REQ_DRAWING, "1" + "0".repeat(255)), sent.get());

            // 가로로 넓은 판: 칸은 정사각형(한 변 = 높이), 그림은 가운데. 판 왼쪽 빈 곳을 눌러도 칠해지지 않음
            panel.beginDrawing();
            canvas.setSize(512, 256);
            assertEquals(256, canvas.side());
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0, 0, 20, 5, 1, false));
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0, 0, 128 + 255, 255, 1, false));
            button(panel, "그림 제출").doClick();
            assertEquals(Message.of(Protocol.REQ_DRAWING, "0".repeat(255) + "1"), sent.get());

            panel.beginVoting(1);
            panel.addCandidate("alice", new PixelDrawing("2" + "0".repeat(255)));
            AbstractButton candidate = button(panel, "alice");
            candidate.doClick();
            assertTrue(candidate instanceof JToggleButton);
            assertTrue(((JToggleButton) candidate).isSelected());
            assertEquals(Message.of(Protocol.REQ_DRAWING_VOTE, "alice"), sent.get());
            panel.removeCandidate("alice");
            assertFalse(containsButton(panel, "alice"));
        });
    }

    private static AbstractButton button(Container parent, String text) {
        AbstractButton result = findButton(parent, text);
        if (result == null) {
            throw new AssertionError("버튼 없음: " + text);
        }
        return result;
    }

    private static boolean containsButton(Container parent, String text) {
        return findButton(parent, text) != null;
    }

    private static AbstractButton findButton(Container parent, String text) {
        for (Component component : parent.getComponents()) {
            if (component instanceof AbstractButton b && b.getText().equals(text)) {
                return b;
            }
            if (component instanceof Container nested) {
                AbstractButton result = findButton(nested, text);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }

    private static <T extends Component> T find(Container parent, Class<T> type) {
        T result = findOrNull(parent, type);
        if (result == null) {
            throw new AssertionError("컴포넌트 없음: " + type.getName());
        }
        return result;
    }

    private static <T extends Component> T findOrNull(Container parent, Class<T> type) {
        for (Component component : parent.getComponents()) {
            if (type.isInstance(component)) {
                return type.cast(component);
            }
            if (component instanceof Container nested) {
                T result = findOrNull(nested, type);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }
}
