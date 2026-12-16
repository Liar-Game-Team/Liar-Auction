package liarauction.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MessageTest {

    @Test
    void encodeAndParse() {
        Message m = Message.of(Protocol.START_ROUND, 3, "별이 빛나는 밤", "고흐", 200);
        assertEquals("START_ROUND|3|별이 빛나는 밤|고흐|200", m.encode());

        Message parsed = Message.parse(m.encode());
        assertEquals(m, parsed);
        assertEquals(3, parsed.intArg(0));
        assertEquals(200, parsed.intArg(3));
    }

    @Test
    void newItemAndRumorMessages() {
        Message request = Message.parse("REQ_USE_ITEM|CERTIFICATE");
        assertEquals(Protocol.REQ_USE_ITEM, request.command());
        assertEquals("CERTIFICATE", request.arg(0));
        assertEquals(
                Message.of(Protocol.ITEM_RESULT, "CERTIFICATE", "진품 판정"),
                Message.parse("ITEM_RESULT|CERTIFICATE|진품 판정"));
        assertEquals(
                Message.of(Protocol.RUMOR, "가짜라는 말이 있어요."),
                Message.parse("RUMOR|가짜라는 말이 있어요."));
    }

    @Test
    void specialCharactersInChat() {
        String text = "가격은 100|200 사이? \\ 백슬래시\n둘째 줄";
        Message m = Message.of(Protocol.BROADCAST_CHAT, "철수", text);
        String line = m.encode();

        assertTrue(line.indexOf('\n') < 0, "한 줄이어야 함");
        assertEquals(List.of("철수", text), Message.parse(line).args());
    }

    @Test
    void emptyArg() {
        Message m = Message.of(Protocol.REQ_CHAT, "");
        assertEquals("", Message.parse(m.encode()).arg(0));
    }

    @Test
    void rejectsUnknownCommand() {
        assertThrows(IllegalArgumentException.class, () -> Message.parse("HELLO|x"));
    }

    @Test
    void rejectsWrongArgCount() {
        assertThrows(IllegalArgumentException.class, () -> Message.parse("REQ_BID"));
        assertThrows(IllegalArgumentException.class, () -> Message.parse("REQ_BID|10|20"));
    }

    @Test
    void rejectsBadEscape() {
        assertThrows(IllegalArgumentException.class, () -> Message.parse("REQ_CHAT|a\\x"));
        assertThrows(IllegalArgumentException.class, () -> Message.parse("REQ_CHAT|a\\"));
    }

    @Test
    void rejectsEmptyLine() {
        assertThrows(IllegalArgumentException.class, () -> Message.parse(""));
    }

    @Test
    void multiplayerBreakAndDrawingMessagesRoundTrip() {
        String pixels = "123456" + "0".repeat(250);
        List<Message> messages = List.of(
                Message.of(Protocol.ROOM_STATE, "alice", "alice,bob", "bob", "", "BEAR:0,BEAR:1"),
                Message.of(Protocol.PHASE, Phase.BREAK_TIME.name(), 60),
                Message.of(Protocol.PHASE, Phase.BREAK_VOTE.name(), 30),
                Message.of(Protocol.MISSION, "비밀 임무"),
                Message.of(Protocol.REQ_DRAWING, pixels),
                Message.of(Protocol.REQ_DRAWING_VOTE, "alice"),
                Message.of(Protocol.DRAWING_VOTE_START, 2),
                Message.of(Protocol.DRAWING_CANDIDATE, "alice", pixels),
                Message.of(Protocol.DRAWING_RESULT, "선정되었습니다"),
                Message.of(Protocol.ROUND_DRAWING, 5, pixels));
        for (Message message : messages) {
            assertEquals(message, Message.parse(message.encode()));
        }
        assertThrows(IllegalArgumentException.class, () -> Message.parse("DRAWING_CANDIDATE|alice"));
        assertThrows(IllegalArgumentException.class, () -> Message.parse("REQ_DRAWING_VOTE"));
    }

    @Test
    void intArgNotNumber() {
        assertThrows(IllegalArgumentException.class, () -> Message.parse("REQ_BID|abc").intArg(0));
    }

    @Test
    void avatarRoundTrip() {
        assertEquals(new liarauction.common.Avatar(liarauction.common.Avatar.Species.CAT, 3),
                liarauction.common.Avatar.parse("CAT:3"));
        assertEquals("BEAR:0,FOX:5", liarauction.common.Avatar.join(
                liarauction.common.Avatar.parseList("BEAR:0,FOX:5")));
        assertEquals(java.util.List.of(), liarauction.common.Avatar.parseList(""));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> liarauction.common.Avatar.parse("CAT:6"));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> liarauction.common.Avatar.parse("CAT"));
    }
}
