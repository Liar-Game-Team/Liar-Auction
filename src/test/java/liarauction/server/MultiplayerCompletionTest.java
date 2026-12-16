package liarauction.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import liarauction.common.GameConfig;
import liarauction.common.Message;
import liarauction.common.Phase;
import liarauction.common.Protocol;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MultiplayerCompletionTest {
    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5, 6})
    @Timeout(value = 15, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void everyPlayerReceivesACompleteGameIncludingBreakAndResults(int playerCount) throws Exception {
        AuctionServer server = new AuctionServer(0, new AuctionTiming(
                Duration.ofMillis(35), Duration.ofMillis(20), Duration.ofMillis(20),
                Duration.ofMillis(60), Duration.ofMillis(15), Duration.ofMillis(20),
                Duration.ofMillis(30), Duration.ofMillis(30)));
        List<TestClient> clients = new ArrayList<>();
        server.start();
        try {
            for (int i = 0; i < playerCount; i++) {
                clients.add(new TestClient(server.getPort()).login("player" + i));
            }
            TestClient host = clients.get(0);
            int roomId = host.createRoom("통합 테스트");
            for (int i = 1; i < clients.size(); i++) {
                clients.get(i).joinRoom(roomId);
            }
            Message start = TestClient.startGame(host, clients.subList(1, clients.size()).toArray(new TestClient[0]));
            int totalRounds = GameConfig.roundsFor(playerCount);
            assertEquals(totalRounds, start.intArg(2));
            for (TestClient client : clients) {
                int rounds = 0;
                int auctions = 0;
                int breakCount = 0;
                int voteCount = 0;
                int missions = 0;
                int results = 0;
                int artworkResults = 0;
                Message msg;
                do {
                    msg = client.read();
                    switch (msg.command()) {
                        case Protocol.START_ROUND -> {
                            rounds++;
                            assertEquals(rounds, msg.intArg(0));
                        }
                        case Protocol.PHASE -> {
                            if (Phase.BREAK_TIME.name().equals(msg.arg(0))) {
                                assertEquals(totalRounds / 2, rounds);
                                breakCount++;
                            } else if (Phase.BREAK_VOTE.name().equals(msg.arg(0))) {
                                voteCount++;
                            }
                        }
                        case Protocol.ROUND_END -> auctions++;
                        case Protocol.MISSION -> missions++;
                        case Protocol.RESULT_PLAYER -> results++;
                        case Protocol.RESULT_ARTWORK -> artworkResults++;
                        default -> { }
                    }
                } while (!Protocol.GAME_OVER.equals(msg.command()));
                assertEquals(totalRounds, rounds);
                assertEquals(totalRounds, auctions);
                assertEquals(1, breakCount);
                // 아무도 그림을 내지 않았으므로 투표는 건너뛴다 (#14)
                assertEquals(0, voteCount);
                assertEquals(1, missions);
                assertEquals(playerCount, results);
                assertEquals(totalRounds, artworkResults);
                // 결과를 본 뒤 "대기실로"를 누르면 방 대기 상태가 온다 (#78)
                client.send(Message.of(Protocol.REQ_RETURN_ROOM));
                client.readUntil(Protocol.ROOM_STATE);
            }
        } finally {
            for (TestClient client : clients) {
                client.close();
            }
            server.stop();
        }
    }
}
