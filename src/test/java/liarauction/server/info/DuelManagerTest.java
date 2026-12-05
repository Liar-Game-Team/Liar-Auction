package liarauction.server.info;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import liarauction.common.Artwork;
import liarauction.common.GameState;
import liarauction.common.Item;
import liarauction.common.Message;
import liarauction.common.PlayerState;
import liarauction.common.Protocol;
import liarauction.server.AuctionServer;
import liarauction.server.GameRoom;
import liarauction.server.TestClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** 경매품 뺏기 결투 (#50) */
@Timeout(15)
class DuelManagerTest {

    private AuctionServer server;
    private TestClient alice;
    private TestClient bob;
    private GameRoom room;
    private Artwork first;

    @BeforeEach
    void setUp() throws IOException {
        server = new AuctionServer(0);
        server.start();
        alice = new TestClient(server.getPort()).login("alice");
        bob = new TestClient(server.getPort()).login("bob");
        int roomId = alice.createRoom("방");
        bob.joinRoom(roomId);
        TestClient.startGame(alice, bob);
        alice.readUntil(Protocol.START_ROUND);
        bob.readUntil(Protocol.START_ROUND);
        room = server.lobby().room(roomId);
        // bob이 1라운드 작품을 가진 상태로
        synchronized (room) {
            GameState game = room.state();
            first = game.deck().get(0);
            game.findPlayer("bob").addArtwork(first);
        }
    }

    @AfterEach
    void tearDown() throws IOException {
        alice.close();
        bob.close();
        server.stop();
    }

    @Test
    void attackerWinsRockPaperScissorsAndTakesTheArtwork() throws IOException {
        room.info().duels().forceNextGame(DuelManager.Game.RPS);
        alice.send(Message.of(Protocol.REQ_STEAL, "bob", 1));
        Message items;
        do {
            items = alice.readUntil(Protocol.ITEMS);
        } while (!items.equals(Message.of(Protocol.ITEMS, 1, 1, 0)));
        Message start = alice.readUntil(Protocol.DUEL_START);
        assertEquals(start, bob.readUntil(Protocol.DUEL_START), "결투 문제는 모두에게");
        assertEquals("RPS", start.arg(1));
        assertEquals("가위,바위,보", start.arg(7));
        int id = start.intArg(0);

        // 비김 → 다시
        alice.send(Message.of(Protocol.REQ_DUEL_ANSWER, id, 0));
        bob.send(Message.of(Protocol.REQ_DUEL_ANSWER, id, 0));
        Message again = alice.readUntil(Protocol.DUEL_START);
        assertTrue(again.arg(6).startsWith("비겼습니다"), again.arg(6));

        alice.send(Message.of(Protocol.REQ_DUEL_ANSWER, id, 1)); // 바위
        bob.send(Message.of(Protocol.REQ_DUEL_ANSWER, id, 0));   // 가위
        Message result = alice.readUntil(Protocol.DUEL_RESULT);
        assertEquals("alice", result.arg(1));
        assertEquals(result, bob.readUntil(Protocol.DUEL_RESULT));
        synchronized (room) {
            assertTrue(room.state().findPlayer("alice").owns(first), "이긴 사람이 가져감");
            assertFalse(room.state().findPlayer("bob").owns(first));
        }

        // 1인당 1번
        alice.send(Message.of(Protocol.REQ_STEAL, "bob", 1));
        assertEquals(Message.of(Protocol.ERROR, "뺏기 아이템이 없습니다"), alice.readUntil(Protocol.ERROR));
    }

    @Test
    void bothWrongMeansTheDefenderKeepsIt() throws IOException {
        room.info().duels().forceNextGame(DuelManager.Game.MATH);
        alice.send(Message.of(Protocol.REQ_STEAL, "bob", 1));
        Message start = alice.readUntil(Protocol.DUEL_START);
        int id = start.intArg(0);
        int wrong = wrongChoice(start);
        alice.send(Message.of(Protocol.REQ_DUEL_ANSWER, id, wrong));
        alice.send(Message.of(Protocol.REQ_DUEL_ANSWER, id, wrong));
        assertEquals(Message.of(Protocol.ERROR, "이미 골랐습니다"), alice.readUntil(Protocol.ERROR), "한 번만");
        bob.send(Message.of(Protocol.REQ_DUEL_ANSWER, id, wrong));
        Message result = bob.readUntil(Protocol.DUEL_RESULT);
        assertEquals("bob", result.arg(1));
        assertTrue(result.arg(5).contains("둘 다 틀렸습니다"), result.arg(5));
        synchronized (room) {
            assertTrue(room.state().findPlayer("bob").owns(first), "지키는 사람이 그대로");
        }
    }

    @Test
    void firstCorrectAnswerWins() throws IOException {
        room.info().duels().forceNextGame(DuelManager.Game.QUIZ);
        alice.send(Message.of(Protocol.REQ_STEAL, "bob", 1));
        Message start = alice.readUntil(Protocol.DUEL_START);
        String answer = DuelManager.QUIZZES.stream().filter(q -> q[0].equals(start.arg(6))).findFirst().orElseThrow()[1];
        int correct = java.util.Arrays.asList(start.arg(7).split(",")).indexOf(answer);
        alice.send(Message.of(Protocol.REQ_DUEL_ANSWER, start.intArg(0), correct));
        assertEquals("alice", alice.readUntil(Protocol.DUEL_RESULT).arg(1));
    }

    @Test
    void timeoutWithOneAnswerGoesToWhoAnswered() throws IOException {
        room.info().duels().setSeconds(1);
        room.info().duels().forceNextGame(DuelManager.Game.RPS);
        alice.send(Message.of(Protocol.REQ_STEAL, "bob", 1));
        Message start = bob.readUntil(Protocol.DUEL_START);
        bob.send(Message.of(Protocol.REQ_DUEL_ANSWER, start.intArg(0), 2));
        Message result = alice.readUntil(Protocol.DUEL_RESULT);
        assertEquals("bob", result.arg(1));
        assertTrue(result.arg(5).startsWith("시간 초과"), result.arg(5));
    }

    @Test
    void rejectsBadRequests() throws IOException {
        bob.send(Message.of(Protocol.REQ_STEAL, "bob", 1));
        assertEquals(Message.of(Protocol.ERROR, "내 작품은 뺏을 수 없습니다"), bob.readUntil(Protocol.ERROR));
        bob.send(Message.of(Protocol.REQ_STEAL, "alice", 1));
        assertEquals(Message.of(Protocol.ERROR, "alice님이 가진 작품이 아닙니다"), bob.readUntil(Protocol.ERROR));
        alice.send(Message.of(Protocol.REQ_STEAL, "bob", 7));
        assertEquals(Message.of(Protocol.ERROR, "없는 작품입니다"), alice.readUntil(Protocol.ERROR));
        alice.send(Message.of(Protocol.REQ_USE_ITEM, Item.STEAL.name()));
        assertEquals(Message.of(Protocol.ERROR, "뺏기는 상대와 작품을 골라서 씁니다"), alice.readUntil(Protocol.ERROR));
        alice.send(Message.of(Protocol.REQ_DUEL_ANSWER, 99, 0));
        assertEquals(Message.of(Protocol.ERROR, "끝났거나 없는 결투입니다"), alice.readUntil(Protocol.ERROR));
        synchronized (room) {
            PlayerState a = room.state().findPlayer("alice");
            assertEquals(1, a.itemCount(Item.STEAL), "실패한 신청은 아이템을 쓰지 않음");
        }
    }

    @Test
    void defenderLeavingCancelsAndRefunds() throws IOException {
        room.info().duels().forceNextGame(DuelManager.Game.RPS);
        alice.send(Message.of(Protocol.REQ_STEAL, "bob", 1));
        alice.readUntil(Protocol.DUEL_START);
        bob.close();
        Message result = alice.readUntil(Protocol.DUEL_RESULT);
        assertEquals(Protocol.NONE, result.arg(1));
        assertEquals(0, room.info().duels().activeDuels());
    }

    /** 암산 문제의 틀린 보기 번호 */
    private static int wrongChoice(Message start) {
        String[] parts = start.arg(6).replace(" = ?", "").split(" ");
        int a = Integer.parseInt(parts[0]);
        int b = Integer.parseInt(parts[2]);
        int answer = switch (parts[1]) {
            case "+" -> a + b;
            case "-" -> a - b;
            default -> a * b;
        };
        String[] choices = start.arg(7).split(",");
        for (int i = 0; i < choices.length; i++) {
            if (Integer.parseInt(choices[i]) != answer) {
                return i;
            }
        }
        throw new AssertionError("틀린 보기가 없음");
    }
}
