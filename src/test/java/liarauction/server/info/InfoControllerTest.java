package liarauction.server.info;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import liarauction.common.Artwork;
import liarauction.common.GameConfig;
import liarauction.common.GameState;
import liarauction.common.Grade;
import liarauction.common.Item;
import liarauction.common.Message;
import liarauction.common.Phase;
import liarauction.common.PlayerState;
import liarauction.common.Protocol;
import liarauction.server.AuctionServer;
import liarauction.server.GameRoom;
import liarauction.server.TestClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class InfoControllerTest {

    private AuctionServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = new AuctionServer(0);
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    @Test
    void eachPlayerStartsWithItemsAndCertificateIsPrivate() throws IOException {
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            TestClient.startGame(alice, bob);

            assertEquals(Message.of(Protocol.ITEMS, 1, 1, 1), readUntil(alice, Protocol.ITEMS));
            assertEquals(Message.of(Protocol.ITEMS, 1, 1, 1), readUntil(bob, Protocol.ITEMS));

            alice.send(Message.of(Protocol.REQ_USE_ITEM, Item.CERTIFICATE.name()));
            Message result = readUntil(alice, Protocol.ITEM_RESULT);
            assertEquals(Item.CERTIFICATE.name(), result.arg(0));
            assertEquals(Message.of(Protocol.ITEMS, 0, 1, 1), readUntil(alice, Protocol.ITEMS));
        }
    }

    @Test
    void jammerMakesTheOpponentsNextRoundRumorFalse() throws IOException {
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            TestClient.startGame(alice, bob);
            readUntil(alice, Protocol.ITEMS);
            readUntil(bob, Protocol.ITEMS);

            GameRoom room = server.lobby().room(roomId);
            Artwork nextArtwork;
            synchronized (room) {
                GameState game = room.state();
                game.setDeck(deck());
                game.setPhase(Phase.REVEAL);
                room.info().onUseItem(game.findPlayer("bob"), Item.JAMMER);
                nextArtwork = game.startNextRound();
                room.info().onRoundStart(nextArtwork);
                game.setPhase(Phase.RUMOR);
                room.info().onRumorPhase(nextArtwork);
            }

            Message jammerResult = readUntil(bob, Protocol.ITEM_RESULT);
            assertEquals(Item.JAMMER.name(), jammerResult.arg(0));
            assertEquals(Protocol.RUMOR, readUntil(alice, Protocol.RUMOR).command());
            assertEquals(Protocol.RUMOR, readUntil(bob, Protocol.RUMOR).command());
            synchronized (room) {
                Grade jammed = room.info().rumorOf("alice").claimedGrade();
                assertNotEquals(nextArtwork.grade(), jammed, "교란 소문은 항상 거짓");
                assertNotEquals(room.info().rumorOf("bob").claimedGrade(), jammed,
                        "교란 소문은 기본 소문과도 달라야 함");
            }
        }
    }

    @Test
    void jammerFromAnyPlayerHitsEveryoneElseNextRound() throws IOException {
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob");
             TestClient carol = new TestClient(server.getPort()).login("carol")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            carol.joinRoom(roomId);
            TestClient.startGame(alice, bob, carol);

            GameRoom room = server.lobby().room(roomId);
            synchronized (room) {
                GameState game = room.state();
                game.setDeck(deck());
                game.setPhase(Phase.REVEAL);
                // 방장이 아닌 bob이 교란 → 다음 라운드에 bob을 뺀 모두(alice, carol)가 거짓 소문
                room.info().onUseItem(game.findPlayer("bob"), Item.JAMMER);

                // 쓴 라운드에는 효과 없음: 모두 같은 소문
                game.setPhase(Phase.RUMOR);
                room.info().onRumorPhase(game.currentArtwork());
                assertEquals(room.info().rumorOf("bob").text(), room.info().rumorOf("alice").text());
                assertEquals(room.info().rumorOf("bob").text(), room.info().rumorOf("carol").text());

                Artwork next = game.startNextRound();
                room.info().onRoundStart(next);
                game.setPhase(Phase.RUMOR);
                room.info().onRumorPhase(next);

                Grade common = room.info().rumorOf("bob").claimedGrade();
                for (String hit : List.of("alice", "carol")) {
                    Grade jammed = room.info().rumorOf(hit).claimedGrade();
                    assertNotEquals(next.grade(), jammed, hit + "는 거짓 소문");
                    assertNotEquals(common, jammed, hit + "는 기본 소문과 다른 소문");
                }

                // 그다음 라운드에는 다시 모두 같은 소문
                Artwork third = game.startNextRound();
                room.info().onRoundStart(third);
                game.setPhase(Phase.RUMOR);
                room.info().onRumorPhase(third);
                assertEquals(room.info().rumorOf("bob").text(), room.info().rumorOf("alice").text());
                assertEquals(room.info().rumorOf("bob").text(), room.info().rumorOf("carol").text());
            }
        }
    }

    @Test
    void everyoneHearsTheSameRumorWithoutJammer() throws IOException {
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            TestClient.startGame(alice, bob);

            GameRoom room = server.lobby().room(roomId);
            for (int i = 0; i < 20; i++) {
                synchronized (room) {
                    GameState game = room.state();
                    game.setPhase(Phase.RUMOR);
                    room.info().onRumorPhase(game.currentArtwork());
                }
                assertEquals(readUntil(alice, Protocol.RUMOR), readUntil(bob, Protocol.RUMOR),
                        "교란이 없으면 모두 같은 소문");
            }
        }
    }

    @Test
    void rejectsItemsOutsideRevealAndJammerOnTheLastRound() throws IOException {
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            TestClient.startGame(alice, bob);

            GameRoom room = server.lobby().room(roomId);
            synchronized (room) {
                GameState game = room.state();
                game.setPhase(Phase.RUMOR);
                assertThrows(IllegalStateException.class,
                        () -> room.info().onUseItem(game.findPlayer("alice"), Item.CERTIFICATE));
                assertEquals(1, game.findPlayer("alice").itemCount(Item.CERTIFICATE));

                game.setDeck(deck());
                for (int round = 1; round < GameConfig.BASE_ROUNDS; round++) {
                    game.startNextRound();
                }
                assertThrows(IllegalStateException.class,
                        () -> room.info().onUseItem(game.findPlayer("alice"), Item.JAMMER));
                assertEquals(1, game.findPlayer("alice").itemCount(Item.JAMMER));
            }
        }
    }

    @Test
    void missionsArriveAtTheSecondHalfAndCountInTheResult() throws IOException {
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            TestClient.startGame(alice, bob);

            GameRoom room = server.lobby().room(roomId);
            synchronized (room) {
                GameState game = room.state();
                game.setDeck(deck());
                // 전반(1~4라운드)에는 미션이 없다
                for (int round = 2; round <= game.breakAfterRound(); round++) {
                    room.info().onRoundStart(game.startNextRound());
                    assertNull(room.info().missionOf("alice"), round + "라운드에는 아직 미션 없음");
                }
                game.setPhase(Phase.BREAK_TIME);
                room.info().assignMissions();
                assertEquals(game.breakAfterRound(), game.round());
            }

            Message missionA = alice.readUntil(Protocol.MISSION);
            Message missionB = bob.readUntil(Protocol.MISSION);
            InfoController.AssignedMission a;
            synchronized (room) {
                a = room.info().missionOf("alice");
                InfoController.AssignedMission b = room.info().missionOf("bob");
                assertEquals(a.text(), missionA.arg(0), "자기 미션만 받음");
                assertEquals(b.text(), missionB.arg(0));
                assertNotEquals(a.mission(), b.mission(), "서로 다른 미션");
                if (a.mission().needsTarget()) {
                    assertEquals("bob", a.target());
                }
                room.info().assignMissions();
                assertSame(a, room.info().missionOf("alice"), "한 게임에 한 번만 나눈다");

                GameState game = room.state();
                game.findPlayer("alice").addArtwork(game.deck().get(0));
                game.finish();
                room.info().onGameOver();
            }

            Message over = alice.readUntil(Protocol.GAME_OVER);
            synchronized (room) {
                PlayerState alicePlayer = room.state().findPlayer("alice");
                int expected = alicePlayer.totalAssets() + room.info().missionBonus(alicePlayer);
                assertTrue(over.arg(1).contains("최종 " + GameConfig.money(expected)), over.arg(1));
            }
            assertTrue(over.arg(1).contains("히든 미션"));
            assertTrue(over.arg(1).contains("alice: " + a.text()), "끝나면 모두의 미션 공개");
        }
    }

    @Test
    void rivalMissionIsRetargetedWhenTheTargetLeaves() throws IOException {
        try (TestClient alice = new TestClient(server.getPort()).login("alice");
             TestClient bob = new TestClient(server.getPort()).login("bob");
             TestClient charlie = new TestClient(server.getPort()).login("charlie")) {
            int roomId = alice.createRoom("방");
            bob.joinRoom(roomId);
            charlie.joinRoom(roomId);
            TestClient.startGame(alice, bob, charlie);

            GameRoom room = server.lobby().room(roomId);
            String owner = null;
            InfoController info;
            InfoController.AssignedMission before = null;
            synchronized (room) {
                // 지정 미션을 받은 사람이 나올 때까지 다시 나눈다 (미션은 무작위)
                do {
                    info = new InfoController(room);
                    info.assignMissions();
                    for (PlayerState p : room.state().players()) {
                        if (info.missionOf(p.nickname()).target() != null) {
                            owner = p.nickname();
                            before = info.missionOf(owner);
                        }
                    }
                } while (owner == null);

                String left = before.target();
                room.state().removePlayer(left);
                info.onPlayerLeft(left);

                InfoController.AssignedMission after = info.missionOf(owner);
                assertEquals(before.mission(), after.mission(), "미션 종류는 그대로");
                assertNotEquals(left, after.target());
                assertNotEquals(owner, after.target(), "자기 자신은 지정하지 않음");
                PlayerState me = room.state().findPlayer(owner);
                PlayerState rival = room.state().findPlayer(after.target());
                me.addArtwork(deck().get(0));
                rival.pay(100);
                assertEquals(after.mission().bonus(), info.missionBonus(me), "새 상대와 비교해 달성할 수 있음");

                // 마지막 상대까지 나가면 지정할 사람이 없으니 그대로 둔다
                room.state().removePlayer(after.target());
                info.onPlayerLeft(after.target());
                assertSame(after, info.missionOf(owner));
            }
            TestClient client = owner.equals("alice") ? alice : owner.equals("bob") ? bob : charlie;
            String expected = info.missionOf(owner).text();
            Message message;
            do {
                message = client.readUntil(Protocol.MISSION);
            } while (!message.arg(0).equals(expected));
        }
    }

    private static List<Artwork> deck() {
        List<Artwork> deck = new ArrayList<>();
        int id = 0;
        for (Grade grade : Grade.values()) {
            for (int i = 0; i < grade.count(); i++) {
                int value = grade == Grade.FAKE ? 0 : grade.minValue() + i;
                deck.add(new Artwork(id++, "작품" + id, "작가", grade, value));
            }
        }
        return deck;
    }

    private static Message readUntil(TestClient client, String command) throws IOException {
        Message message;
        do {
            message = client.read();
        } while (!command.equals(message.command()));
        return message;
    }
}
