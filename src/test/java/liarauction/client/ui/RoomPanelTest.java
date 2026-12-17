package liarauction.client.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import liarauction.common.Message;
import liarauction.common.Protocol;
import org.junit.jupiter.api.Test;

class RoomPanelTest {

    @Test
    void hostCanStartOnlyWhenOthersAreReady() throws Exception {
        AtomicReference<Message> sent = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            RoomPanel panel = new RoomPanel(sent::set);
            panel.enter(1, "방", 6, false);
            JButton start = button(panel, "게임 시작");
            JButton ready = button(panel, "준비");

            // 방장 혼자
            panel.update("철수", "철수", List.of("철수"), List.of());
            assertTrue(start.isVisible());
            assertFalse(start.isEnabled());
            assertFalse(ready.isVisible());

            // 2명, 영희 아직 준비 안 함
            panel.update("철수", "철수", List.of("철수", "영희"), List.of());
            assertFalse(start.isEnabled());

            // 영희 준비 → 방장 시작 가능
            panel.update("철수", "철수", List.of("철수", "영희"), List.of("영희"));
            assertTrue(start.isEnabled());
            start.doClick();
            assertEquals(Message.of(Protocol.REQ_START), sent.get());
        });
    }

    @Test
    void playersStillViewingResultsBlockTheStart() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RoomPanel panel = new RoomPanel(m -> { });
            panel.enter(1, "방", 6, false);
            JButton start = button(panel, "게임 시작");
            panel.update("철수", "철수", List.of("철수", "영희"), List.of(), List.of("영희"));
            assertFalse(start.isEnabled(), "결과를 보는 사람이 있으면 시작 못 함");
            assertTrue(labels(panel).contains("지난 게임 결과를 보고 있는 사람이 돌아오면 시작할 수 있습니다"));
        });
    }

    @Test
    void pickCharacterOnlyBeforeReady() throws Exception {
        List<Message> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            RoomPanel panel = new RoomPanel(sent::add);
            panel.enter(1, "방", 6, false);
            panel.update("영희", "철수", List.of("철수", "영희"), List.of(), List.of(),
                    liarauction.common.Avatar.parseList("BEAR:0,BEAR:1"));
            RoomPanel.CharacterPicker picker = panel.picker();
            assertEquals(liarauction.common.Avatar.parse("BEAR:1"), picker.current());

            picker.speciesButton(liarauction.common.Avatar.Species.RABBIT).doClick();
            assertEquals(Message.of(Protocol.REQ_CHARACTER, "RABBIT", 1), sent.get(sent.size() - 1));
            picker.colorButton(4).doClick();
            assertEquals(Message.of(Protocol.REQ_CHARACTER, "BEAR", 4), sent.get(sent.size() - 1),
                    "서버가 바꿔 주기 전이라 지금 동물(곰) 기준");

            panel.update("영희", "철수", List.of("철수", "영희"), List.of("영희"), List.of(),
                    liarauction.common.Avatar.parseList("BEAR:0,RABBIT:1"));
            assertFalse(picker.speciesButton(liarauction.common.Avatar.Species.CAT).isEnabled(), "준비하면 못 바꿈");
            assertFalse(picker.colorButton(2).isEnabled());
        });
    }

    @Test
    void otherPlayersToggleReady() throws Exception {
        AtomicReference<Message> sent = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            RoomPanel panel = new RoomPanel(sent::set);
            panel.enter(1, "방", 6, false);
            JButton ready = button(panel, "준비");

            panel.update("영희", "철수", List.of("철수", "영희"), List.of());
            assertTrue(ready.isVisible());
            assertFalse(button(panel, "게임 시작").isVisible());
            ready.doClick();
            assertEquals(Message.of(Protocol.REQ_READY, true), sent.get());

            panel.update("영희", "철수", List.of("철수", "영희"), List.of("영희"));
            assertEquals("준비 취소", ready.getText());
            ready.doClick();
            assertEquals(Message.of(Protocol.REQ_READY, false), sent.get());
        });
    }

    @Test
    void leaveButtonSendsLeaveRoom() throws Exception {
        AtomicReference<Message> sent = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            RoomPanel panel = new RoomPanel(sent::set);
            panel.enter(3, "초보만", 4, true);
            assertTrue(labels(panel).contains("[비밀방] 3번 방 - 초보만"));
            button(panel, "방 나가기").doClick();
            assertEquals(Message.of(Protocol.REQ_LEAVE_ROOM), sent.get());
        });
    }

    @Test
    void parsesRoomList() {
        assertEquals(List.of(), RoomListPanel.parse(""));
        assertEquals(List.of(
                        new RoomListPanel.RoomRow(1, "초보만", 2, 4, false, false),
                        new RoomListPanel.RoomRow(3, "비밀", 6, 6, true, true)),
                RoomListPanel.parse("1,초보만,2,4,false,false;3,비밀,6,6,true,true"));
    }

    @Test
    void resultRowsParseAndWinnerText() {
        ResultBoard.PlayerRow first = ResultBoard.PlayerRow.from(
                Message.of(Protocol.RESULT_PLAYER, 1, "철수", 230, 900, 7, 100, 1230, "[큰손] 미션", true));
        assertEquals(new ResultBoard.PlayerRow(1, "철수", 230, 900, 7, 100, 1230, "[큰손] 미션", true), first);
        ResultBoard.PlayerRow tie = new ResultBoard.PlayerRow(1, "영희", 1230, 0, 0, 0, 1230, "", false);
        ResultBoard.PlayerRow third = new ResultBoard.PlayerRow(3, "민수", 500, 0, 0, 0, 500, "", false);
        assertEquals("우승: 철수", ResultBoard.winnerText(List.of(first, third)));
        assertEquals("공동 1위: 철수, 영희", ResultBoard.winnerText(List.of(first, tie, third)));

        assertEquals(new ResultBoard.ArtworkRow(2, "별밤", "김화백", "명작", 512, "유찰"),
                ResultBoard.ArtworkRow.from(Message.of(Protocol.RESULT_ARTWORK, 2, "별밤", "김화백", "명작", 512, "유찰")));
    }

    @Test
    void statusShowsEveryPlayersCashInManwon() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StatusPanel status = new StatusPanel();
            status.startGame("철수", List.of("철수", "영희", "민수"), 1000, 8);
            status.setCash("영희", 890);
            status.removePlayer("민수");
            assertTrue(labels(status).contains("내 현금 1000만원"), labels(status).toString());
            assertTrue(labels(status).contains("·   함께하는 사람: 영희"), labels(status).toString());
        });
    }

    @Test
    void gameShowsPlayersAndUpdatesArtworkCountsFromRoundResults() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(message -> { });
            List<String> players = List.of("철수", "영희", "민수", "하나", "둘", "셋");
            game.startGame("철수", players, 1000, 12);
            assertTrue(labels(game).contains("철수 (나) · 작품 0점"));
            assertTrue(labels(game).contains("셋 · 작품 0점"));

            game.handle(Message.of(Protocol.START_ROUND, 1, "작품", "작가", 100));
            game.handle(Message.of(Protocol.ROUND_END, "영희", 110));
            game.handle(Message.of(Protocol.ROUND_END, "영희", 110));
            assertTrue(labels(game).contains("영희 · 작품 1점"));
            game.handle(Message.of(Protocol.START_ROUND, 2, "작품 2", "작가", 100));
            game.handle(Message.of(Protocol.ROUND_END, Protocol.NONE, 0));
            assertTrue(labels(game).contains("영희 · 작품 1점"));

            game.handle(Message.of(Protocol.PLAYER_LEFT, "영희"));
            assertFalse(labels(game).contains("영희 · 작품 1점"));
            game.startGame("철수", List.of("철수", "영희"), 1000, 8);
            assertTrue(labels(game).contains("영희 · 작품 0점"));
            game.stop();
        });
    }

    private static JButton button(Container parent, String text) {
        for (Component c : all(parent)) {
            if (c instanceof JButton b && b.getText().equals(text)) {
                return b;
            }
        }
        throw new AssertionError("버튼 없음: " + text);
    }

    private static List<String> labels(Container parent) {
        List<String> texts = new ArrayList<>();
        for (Component c : all(parent)) {
            if (c instanceof JLabel l) {
                texts.add(l.getText());
            }
        }
        return texts;
    }

    private static List<Component> all(Container parent) {
        List<Component> out = new ArrayList<>();
        for (Component c : parent.getComponents()) {
            out.add(c);
            if (c instanceof Container inner) {
                out.addAll(all(inner));
            }
        }
        return out;
    }
}
