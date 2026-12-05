package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import liarauction.common.Message;
import liarauction.common.Protocol;
import org.junit.jupiter.api.Test;

class GamePanelTest {

    @Test
    void staysInTheHallAfterGameOverUntilReturnOrLeave() throws Exception {
        List<Message> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(sent::add);
            game.startGame("권이건", List.of("권이건", "주성진"), 1000, 8);
            assertFalse(game.endBar().isVisible(), "게임 중에는 종료 막대가 없음");

            game.handle(Message.of(Protocol.RESULT_PLAYER, 1, "권이건", 900, 300, 1, 0, 1200, "", false));
            game.handle(Message.of(Protocol.RESULT_PLAYER, 2, "주성진", 1000, 0, 0, 0, 1000, "", false));
            game.handle(Message.of(Protocol.GAME_OVER, "권이건", "순위"));
            assertTrue(game.endBar().isVisible(), "끝나면 종료 막대");

            // 끝난 뒤에도 채팅은 그대로
            game.handle(Message.of(Protocol.BROADCAST_CHAT, "주성진", "한 판 더?"));
            assertEquals("주성진: 한 판 더?", game.floatingChat().chat().lastLine());

            game.endBar().returnButton.doClick();
            assertEquals(Message.of(Protocol.REQ_RETURN_ROOM), sent.get(sent.size() - 1));
            assertFalse(game.endBar().returnButton.isEnabled(), "두 번 보내지 않게");
            game.endBar().leaveButton.doClick();
            assertEquals(Message.of(Protocol.REQ_LEAVE_ROOM), sent.get(sent.size() - 1));

            game.startGame("권이건", List.of("권이건", "주성진"), 1000, 8);
            assertFalse(game.endBar().isVisible(), "새 게임이면 다시 숨김");
        });
    }
}
