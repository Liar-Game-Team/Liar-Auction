package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import liarauction.common.GameConfig;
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

    @Test
    void resultBoardShowsEachArtworkWithPriceAndRealValue() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(m -> { });
            game.startGame("권이건", List.of("권이건", "주성진"), 1000, 8);
            game.handle(Message.of(Protocol.START_ROUND, 1, "바위 위의 도시", "고야", 100));
            game.handle(Message.of(Protocol.ROUND_END, "권이건", 250));
            game.handle(Message.of(Protocol.START_ROUND, 2, "플레이어의 그림", "주성진", 100));
            game.handle(Message.of(Protocol.ROUND_DRAWING, 2, "1".repeat(256)));
            game.handle(Message.of(Protocol.ROUND_END, Protocol.NONE, 0));
            game.handle(Message.of(Protocol.RESULT_PLAYER, 1, "권이건", 750, 461, 1, 0, 1211, "", false));
            game.handle(Message.of(Protocol.RESULT_PLAYER, 2, "주성진", 1000, 0, 0, 0, 1000, "", false));
            game.handle(Message.of(Protocol.RESULT_ARTWORK, 1, "바위 위의 도시", "고야", "명작", 461, "권이건"));
            game.handle(Message.of(Protocol.RESULT_ARTWORK, 2, "플레이어의 그림", "주성진", "보통", 180, "유찰"));
            game.handle(Message.of(Protocol.GAME_OVER, "권이건", "순위"));

            ResultBoard board = game.resultBoard();
            assertEquals("우승: 권이건", board.winner());
            assertEquals(2, board.artworkCount());
            List<String> sold = board.artworkCard(0).lines;
            assertTrue(sold.contains("낙찰 권이건 (나) · 250만원"), sold.toString());
            assertTrue(sold.contains("실제 가치 461만원"));
            assertTrue(sold.contains("+211만원 이득"));
            assertTrue(board.artworkCard(1).lines.contains("유찰"));

            game.endBar().resultButton.doClick();
            assertEquals(null, game.resultBoard(), "경매장 보기");
            game.endBar().resultButton.doClick();
            assertEquals(board, game.resultBoard(), "다시 결과 보기");
        });
    }

    @Test
    void profitText() {
        assertEquals("+211만원 이득", ResultBoard.profitText(461, 250));
        assertEquals("-90만원 손해", ResultBoard.profitText(0, 90));
        assertEquals("본전", ResultBoard.profitText(100, 100));
    }

    @Test
    void ownedArtworksWindowListsWhatIWon() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(m -> { });
            game.startGame("권이건", List.of("권이건", "주성진"), 1000, 8);
            game.handle(Message.of(Protocol.START_ROUND, 1, "바위 위의 도시", "고야", 100));
            game.handle(Message.of(Protocol.ROUND_END, "권이건", 250));
            game.handle(Message.of(Protocol.START_ROUND, 2, "붉은 정원", "엘 그레코", 100));
            game.handle(Message.of(Protocol.ROUND_END, "주성진", 300));

            OwnedArtworksWindow window = game.ownedWindow();
            assertEquals(List.of(new OwnedArtworksWindow.Owned(1, "바위 위의 도시", "고야", 250, null)), window.owned());
            assertFalse(window.isVisible());
            game.info().ownedButton().doClick();
            assertTrue(window.isVisible(), "버튼으로 열기");
            assertEquals("보유 작품 (1)", game.info().ownedButton().getText());
            game.info().ownedButton().doClick();
            assertFalse(window.isVisible(), "다시 누르면 닫기");

            game.startGame("권이건", List.of("권이건", "주성진"), 1000, 8);
            assertEquals(List.of(), window.owned(), "새 게임이면 비움");
        });
    }

    @Test
    void certificateUnrollsAScrollOnlyForMe() throws Exception {
        List<Message> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(sent::add);
            game.startGame("권이건", List.of("권이건", "주성진"), 1000, 8);
            game.handle(Message.of(Protocol.START_ROUND, 1, "바위 위의 도시", "고야", 100));
            game.handle(Message.of(Protocol.ITEMS, 1, 1, 1));
            game.handle(Message.of(Protocol.PHASE, "REVEAL", 10));
            assertTrue(game.info().certificateButton().isEnabled());
            game.info().certificateButton().doClick();
            assertEquals(Message.of(Protocol.REQ_USE_ITEM, "CERTIFICATE"), sent.get(sent.size() - 1));

            assertFalse(game.certificateScroll().isVisible());
            game.handle(Message.of(Protocol.ITEM_RESULT, "CERTIFICATE", "감정 결과: 진품"));
            assertTrue(game.certificateScroll().isVisible(), "감정서는 두루마리로");
            assertEquals("감정 결과: 진품", game.certificateScroll().text());
            game.handle(Message.of(Protocol.ITEMS, 0, 1, 1));
            assertFalse(game.info().certificateButton().isEnabled(), "다 쓰면 못 누름");

            game.handle(Message.of(Protocol.ITEM_RESULT, "JAMMER", "다음 라운드에"));
            game.handle(Message.of(Protocol.START_ROUND, 2, "농가가 있는 모랫길", "얀 판 호이언", 100));
            assertFalse(game.certificateScroll().isVisible(), "다음 라운드면 닫힘");
        });
    }

    @Test
    void certificateNeverCoversTheArtworkAndClosesWhenBiddingStarts() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(m -> { });
            game.startGame("권이건", List.of("권이건", "주성진"), 1000, 8);
            game.handle(Message.of(Protocol.START_ROUND, 1, "바위 위의 도시", "고야", 100));
            game.handle(Message.of(Protocol.PHASE, "REVEAL", 10));
            game.handle(Message.of(Protocol.ITEM_RESULT, "CERTIFICATE", "감정 결과: 진품"));
            game.setSize(1108, 785);
            layout(game);
            layout(game);

            CertificateScroll scroll = game.certificateScroll();
            Component art = search(game, ArtworkCanvas.class);
            java.awt.Rectangle picture = SwingUtilities.convertRectangle(art.getParent(), art.getBounds(), game);
            java.awt.Rectangle paper = SwingUtilities.convertRectangle(scroll.getParent(), scroll.getBounds(), game);
            assertTrue(picture.width > 100, "그림이 배치됨");
            assertFalse(paper.intersects(picture), "감정서가 그림을 가리지 않음: " + paper + " / " + picture);

            game.handle(Message.of(Protocol.PHASE, "NEGOTIATION", 30));
            assertTrue(scroll.isVisible(), "협상 때는 계속 볼 수 있음");
            game.handle(Message.of(Protocol.PHASE, "AUCTION", 20));
            assertFalse(scroll.isVisible(), "경매가 시작되면 닫힘 (#94)");
        });
    }

    @Test
    void stealPicksAnOpponentsArtworkAndDuelMovesIt() throws Exception {
        List<Message> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(sent::add);
            game.startGame("권이건", List.of("권이건", "주성진"), 1000, 8);
            game.handle(Message.of(Protocol.START_ROUND, 1, "바위 위의 도시", "고야", 100));
            game.handle(Message.of(Protocol.ITEMS, 1, 1, 1));
            game.handle(Message.of(Protocol.PHASE, "AUCTION", 10));
            game.handle(Message.of(Protocol.ROUND_END, "주성진", 250));
            assertTrue(game.info().stealButton().isEnabled(), "뺏기는 아무 때나");

            game.info().stealButton().doClick();
            assertTrue(game.stealPicker().isVisible());
            assertEquals(1, game.stealPicker().buttons().size(), "상대가 가진 작품만");
            game.stealPicker().buttons().get(0).doClick();
            assertEquals(Message.of(Protocol.REQ_STEAL, "주성진", 1), sent.get(sent.size() - 1));

            game.handle(Message.of(Protocol.DUEL_START, 7, "RPS", "권이건", "주성진", 1, "바위 위의 도시",
                    "가위바위보! 하나를 고르세요", "가위,바위,보", 10));
            assertTrue(game.duelWindow().isVisible());
            assertFalse(game.info().stealButton().isEnabled(), "결투 중에는 못 씀");
            game.duelWindow().choiceButtons().get(1).doClick();
            assertEquals(Message.of(Protocol.REQ_DUEL_ANSWER, 7, 1), sent.get(sent.size() - 1));
            assertFalse(game.duelWindow().choiceButtons().get(0).isEnabled(), "한 번만 고름");

            game.handle(Message.of(Protocol.DUEL_RESULT, 7, "권이건", "권이건", "주성진", 1, "권이건 바위 : 가위 주성진"));
            assertTrue(game.duelWindow().status().contains("권이건 바위 : 가위 주성진"), game.duelWindow().status());
            assertEquals(1, game.gallery().artworkCount("권이건"));
            assertEquals(0, game.gallery().artworkCount("주성진"));
            assertEquals(List.of(new OwnedArtworksWindow.Owned(1, "바위 위의 도시", "고야", 250, null, true)),
                    game.ownedWindow().owned(), "뺏어 온 작품이 보유 작품에");
        });
    }

    @Test
    void spectatorsCannotAnswer() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(m -> { });
            game.startGame("민수", List.of("권이건", "주성진", "민수"), 1000, 8);
            game.handle(Message.of(Protocol.DUEL_START, 3, "MATH", "권이건", "주성진", 1, "바위 위의 도시",
                    "12 + 30 = ?", "42,41,52,43", 10));
            assertTrue(game.duelWindow().isVisible(), "관전");
            assertFalse(game.duelWindow().choiceButtons().get(0).isEnabled());
        });
    }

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
            game.handle(Message.of(Protocol.START_ROUND, 1, "바위 위의 도시", "고야", 100));
            assertTrue(reveal.isActive());
            game.handle(Message.of(Protocol.START_ROUND, 2, "농가가 있는 모랫길", "얀 판 호이언", 100));
            assertTrue(reveal.isActive());

            game.stop();
            assertFalse(reveal.isActive());
        });
    }

    @Test
    void narrowWindowKeepsTheArtworkLargeAndMyCashVisible() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(m -> { });
            game.startGame("권이건", List.of("권이건", "주성진", "민수", "영희"), 1000, 8);
            game.handle(Message.of(Protocol.START_ROUND, 1, "바위 위의 도시", "고야", 100));
            game.handle(Message.of(Protocol.PHASE, "AUCTION", 20));
            // 화면 절반에 붙인 창 → 넓은 창 → 다시 좁은 창
            for (int[] size : new int[][] {{719, 822}, {1108, 785}, {719, 822}}) {
                game.setSize(size[0], size[1]);
                layout(game);
                layout(game);
                Component art = find(game, ArtworkCanvas.class);
                assertTrue(art.getWidth() >= 200, size[0] + " 폭에서 그림 너비 " + art.getWidth());
                StatusPanel status = find(game, StatusPanel.class);
                for (Component label : status.getComponents()) {
                    if (label instanceof javax.swing.JLabel text && text.getText().startsWith("내 현금")) {
                        assertTrue(label.getWidth() >= label.getPreferredSize().width, "내 현금이 잘리지 않음");
                        assertTrue(label.getY() + label.getPreferredSize().height <= status.getHeight(), "한 줄 안에");
                    }
                }
            }
        });
    }

    @Test
    void bidsAndResultsShowPaddleCountdownStampAndReactions() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<Sounds.Effect> played = new ArrayList<>();
            GamePanel game = new GamePanel(m -> { }, new Sounds() {
                @Override
                void play(Effect effect) {
                    played.add(effect);
                }
            });
            game.startGame("권이건", List.of("권이건", "주성진", "민수"), 1000, 8);
            game.handle(Message.of(Protocol.START_ROUND, 1, "작품", "작가", 100));
            game.handle(Message.of(Protocol.PHASE, "AUCTION", 20));
            AuctionPanel auction = find(game, AuctionPanel.class);
            assertEquals(-1, auction.shownSeconds(), "입찰 전 20초 남았을 때는 숫자가 없다");

            game.handle(Message.of(Protocol.UPDATE_BID, "주성진", 150));
            assertEquals("주성진", game.gallery().paddleHolder());
            assertEquals(5, auction.shownSeconds());
            game.handle(Message.of(Protocol.UPDATE_BID, "권이건", 200));
            assertEquals("권이건", game.gallery().paddleHolder());
            game.handle(Message.of(Protocol.UPDATE_BID, Protocol.NONE, 100));
            assertEquals(null, game.gallery().paddleHolder(), "입찰이 취소되면 팻말을 내린다");
            assertEquals(-1, auction.shownSeconds());

            game.handle(Message.of(Protocol.UPDATE_BID, "주성진", 110));
            game.handle(Message.of(Protocol.ROUND_END, "주성진", 110));
            assertEquals(-1, auction.shownSeconds());
            assertTrue(game.stamp().isVisible());
            assertEquals("낙찰! 주성진 · 110만원", game.stamp().text());
            assertEquals(PlayerGallery.Mood.HAPPY, game.gallery().moodOf("주성진"));
            assertEquals(PlayerGallery.Mood.CALM, game.gallery().moodOf("권이건"));
            assertEquals(List.of(Sounds.Effect.CURTAIN, Sounds.Effect.BID, Sounds.Effect.GAVEL),
                    played.stream().distinct().filter(e -> e != Sounds.Effect.TICK).toList());

            game.handle(Message.of(Protocol.START_ROUND, 2, "작품 2", "작가", 100));
            assertFalse(game.stamp().isVisible());
            assertEquals(PlayerGallery.Mood.CALM, game.gallery().moodOf("주성진"));
            played.clear();
            game.handle(Message.of(Protocol.ROUND_END, Protocol.NONE, 0));
            assertEquals("유찰 아무도 사지 않았습니다", game.stamp().text());
            assertEquals(PlayerGallery.Mood.SAD, game.gallery().moodOf("민수"));
            assertTrue(played.isEmpty(), "유찰에는 낙찰 망치 소리가 없다");
            game.stop();
        });
    }

    /** 창을 띄우지 않고 안쪽까지 배치한다 */
    private static void layout(Container parent) {
        parent.doLayout();
        for (Component component : parent.getComponents()) {
            if (component instanceof Container nested) {
                layout(nested);
            }
        }
    }

    private static <T extends Component> T find(Container parent, Class<T> type) {
        T result = search(parent, type);
        if (result == null) {
            throw new AssertionError("Component not found: " + type.getName());
        }
        return result;
    }

    private static <T extends Component> T search(Container parent, Class<T> type) {
        for (Component component : parent.getComponents()) {
            if (type.isInstance(component)) {
                return type.cast(component);
            }
            if (component instanceof Container nested) {
                T result = search(nested, type);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }
}
