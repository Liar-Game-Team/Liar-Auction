package liarauction.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import liarauction.common.GameState;
import liarauction.common.Message;
import liarauction.common.Phase;
import liarauction.common.Grade;
import liarauction.common.Protocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class PlayerDrawingIntegrationTest {
    @Test
    @Timeout(15)
    void playerArtworkIsVotedIntoNextRoundAndItsCreatorCanBid() throws Exception {
        AuctionServer server = new AuctionServer(0, new AuctionTiming(
                Duration.ofMillis(70), Duration.ofMillis(30), Duration.ofMillis(30),
                Duration.ofMillis(250), Duration.ofMillis(20), Duration.ofMillis(80),
                Duration.ofSeconds(5), Duration.ofMillis(1000)));
        server.start();
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            TestClient.startGame(alice, bob);
            alice.send(Message.of(Protocol.REQ_DRAWING, "1".repeat(256)));
            assertTrue(alice.readUntil(Protocol.ERROR).arg(0).contains("제출 시간"));
            awaitPhase(alice, Phase.BREAK_TIME);
            awaitPhase(bob, Phase.BREAK_TIME);
            String aliceArt = "1" + "0".repeat(255);
            String bobArt = "2" + "0".repeat(255);
            alice.send(Message.of(Protocol.REQ_DRAWING, aliceArt));
            bob.send(Message.of(Protocol.REQ_DRAWING, bobArt));
            assertTrue(alice.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("제출"));
            assertTrue(bob.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("제출"));
            long voteStarted = System.nanoTime();
            assertEquals(2, alice.readUntil(Protocol.DRAWING_VOTE_START).intArg(0));
            assertTrue(System.nanoTime() - voteStarted < Duration.ofSeconds(1).toNanos());
            assertEquals(2, bob.readUntil(Protocol.DRAWING_VOTE_START).intArg(0));
            alice.readUntil(Protocol.DRAWING_CANDIDATE);
            alice.readUntil(Protocol.DRAWING_CANDIDATE);
            bob.readUntil(Protocol.DRAWING_CANDIDATE);
            bob.readUntil(Protocol.DRAWING_CANDIDATE);
            alice.send(Message.of(Protocol.REQ_DRAWING_VOTE, "alice"));
            bob.send(Message.of(Protocol.REQ_DRAWING_VOTE, "alice"));
            assertTrue(alice.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("투표"));
            assertTrue(bob.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("투표"));
            assertEquals(Message.of(Protocol.ROUND_DRAWING, 5, aliceArt), alice.readUntil(Protocol.ROUND_DRAWING));
            assertEquals(Message.of(Protocol.ROUND_DRAWING, 5, aliceArt), bob.readUntil(Protocol.ROUND_DRAWING));
            awaitPhase(alice, Phase.AUCTION);
            awaitPhase(bob, Phase.AUCTION);
            alice.send(Message.of(Protocol.REQ_BID, 10));
            assertEquals(Message.of(Protocol.UPDATE_BID, "alice", 110), alice.readUntil(Protocol.UPDATE_BID));
            assertEquals(Message.of(Protocol.ROUND_END, "alice", 110), alice.readUntil(Protocol.ROUND_END));
            GameState game = server.lobby().room(roomId).state();
            assertTrue(Grade.NORMAL.isValidValue(game.deck().get(4).realValue()));
            assertEquals("alice", game.deck().get(4).artist());
        } finally {
            server.stop();
        }
    }

    @Test
    @Timeout(10)
    void skipsBreakVoteWhenNobodySubmitsADrawing() throws Exception {
        AuctionServer server = new AuctionServer(0, new AuctionTiming(
                Duration.ofMillis(25), Duration.ofMillis(10), Duration.ofMillis(10),
                Duration.ofMillis(50), Duration.ofMillis(10), Duration.ofMillis(10),
                Duration.ofSeconds(1), Duration.ofSeconds(2)));
        server.start();
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            TestClient.startGame(alice, bob);
            awaitPhase(alice, Phase.BREAK_TIME);

            long skipStarted = System.nanoTime();
            assertTrue(alice.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("투표를 건너뜁니다"));
            assertEquals(5, alice.readUntil(Protocol.START_ROUND).intArg(0));
            assertTrue(System.nanoTime() - skipStarted < Duration.ofMillis(1700).toNanos());
        } finally {
            server.stop();
        }
    }

    @Test
    @Timeout(10)
    void leavingDuringBreakRemovesSubmittedDrawingBeforeVotingStarts() throws Exception {
        AuctionServer server = new AuctionServer(0, new AuctionTiming(
                Duration.ofMillis(25), Duration.ofMillis(10), Duration.ofMillis(10),
                Duration.ofMillis(50), Duration.ofMillis(10), Duration.ofMillis(10),
                Duration.ofSeconds(1), Duration.ofMillis(250)));
        server.start();
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob");
             TestClient charlie = new TestClient(server.getPort()).login("charlie")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            charlie.joinRoom(roomId);
            TestClient.startGame(alice, bob, charlie);
            awaitPhase(alice, Phase.BREAK_TIME);
            awaitPhase(bob, Phase.BREAK_TIME);
            awaitPhase(charlie, Phase.BREAK_TIME);

            alice.send(Message.of(Protocol.REQ_DRAWING, "1".repeat(256)));
            assertTrue(alice.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("제출"));
            alice.send(Message.of(Protocol.REQ_LEAVE_ROOM));
            assertEquals(Protocol.ROOM_LEFT, alice.readUntil(Protocol.ROOM_LEFT).command());
            assertEquals(Message.of(Protocol.PLAYER_LEFT, "alice"), bob.readUntil(Protocol.PLAYER_LEFT));
            assertEquals(Message.of(Protocol.PLAYER_LEFT, "alice"), charlie.readUntil(Protocol.PLAYER_LEFT));

            bob.send(Message.of(Protocol.REQ_DRAWING, "2".repeat(256)));
            charlie.send(Message.of(Protocol.REQ_DRAWING, "3".repeat(256)));
            assertTrue(bob.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("제출"));
            assertTrue(charlie.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("제출"));
            assertEquals(2, bob.readUntil(Protocol.DRAWING_VOTE_START).intArg(0));
            assertEquals(2, charlie.readUntil(Protocol.DRAWING_VOTE_START).intArg(0));

            List<String> candidates = List.of(
                    bob.readUntil(Protocol.DRAWING_CANDIDATE).arg(0),
                    bob.readUntil(Protocol.DRAWING_CANDIDATE).arg(0));
            // bob과 charlie가 동시에 제출하므로 후보 순서는 정해져 있지 않다
            assertEquals(java.util.Set.of("bob", "charlie"), java.util.Set.copyOf(candidates));
        } finally {
            server.stop();
        }
    }

    @Test
    @Timeout(10)
    void leavingDuringVotingRemovesDepartedArtistAndTheirVote() throws Exception {
        AuctionServer server = new AuctionServer(0, new AuctionTiming(
                Duration.ofMillis(25), Duration.ofMillis(10), Duration.ofMillis(10),
                Duration.ofMillis(50), Duration.ofMillis(10), Duration.ofMillis(10),
                Duration.ofSeconds(1), Duration.ofMillis(250)));
        server.start();
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob");
             TestClient charlie = new TestClient(server.getPort()).login("charlie")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            charlie.joinRoom(roomId);
            TestClient.startGame(alice, bob, charlie);
            awaitPhase(alice, Phase.BREAK_TIME);
            awaitPhase(bob, Phase.BREAK_TIME);
            awaitPhase(charlie, Phase.BREAK_TIME);

            alice.send(Message.of(Protocol.REQ_DRAWING, "1".repeat(256)));
            bob.send(Message.of(Protocol.REQ_DRAWING, "2".repeat(256)));
            charlie.send(Message.of(Protocol.REQ_DRAWING, "3".repeat(256)));
            alice.readUntil(Protocol.DRAWING_RESULT);
            bob.readUntil(Protocol.DRAWING_RESULT);
            charlie.readUntil(Protocol.DRAWING_RESULT);
            for (TestClient client : List.of(alice, bob, charlie)) {
                assertEquals(3, client.readUntil(Protocol.DRAWING_VOTE_START).intArg(0));
                client.readUntil(Protocol.DRAWING_CANDIDATE);
                client.readUntil(Protocol.DRAWING_CANDIDATE);
                client.readUntil(Protocol.DRAWING_CANDIDATE);
            }

            alice.send(Message.of(Protocol.REQ_DRAWING_VOTE, "alice"));
            assertTrue(alice.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("투표"));
            alice.send(Message.of(Protocol.REQ_LEAVE_ROOM));
            assertEquals(Protocol.ROOM_LEFT, alice.readUntil(Protocol.ROOM_LEFT).command());
            assertEquals(Message.of(Protocol.PLAYER_LEFT, "alice"), bob.readUntil(Protocol.PLAYER_LEFT));
            assertEquals(Message.of(Protocol.PLAYER_LEFT, "alice"), charlie.readUntil(Protocol.PLAYER_LEFT));

            bob.send(Message.of(Protocol.REQ_DRAWING_VOTE, "charlie"));
            charlie.send(Message.of(Protocol.REQ_DRAWING_VOTE, "charlie"));
            assertTrue(bob.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("투표"));
            assertTrue(charlie.readUntil(Protocol.DRAWING_RESULT).arg(0).contains("투표"));
            Message drawing = bob.readUntil(Protocol.ROUND_DRAWING);
            assertEquals(5, drawing.intArg(0));
            assertEquals("3".repeat(256), drawing.arg(1));
        } finally {
            server.stop();
        }
    }

    private static void awaitPhase(TestClient client, Phase phase) throws IOException {
        Message message;
        do {
            message = client.readUntil(Protocol.PHASE);
        } while (!phase.name().equals(message.arg(0)));
    }
}
