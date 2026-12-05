package liarauction.server.info;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import liarauction.common.Artwork;
import liarauction.common.GameState;
import liarauction.common.Item;
import liarauction.common.Message;
import liarauction.common.Phase;
import liarauction.common.PlayerState;
import liarauction.common.Protocol;
import liarauction.server.GameRoom;

/**
 * 경매품 뺏기 결투 (#50). 뺏기 아이템(1인당 1개)을 쓰면 상대가 가진 작품 하나를 걸고 미니게임으로 겨룬다.
 * 공격한 사람이 이기면 그 작품을 가져오고, 비기거나 시간이 지나면 지키는 사람이 그대로 가진다.
 *
 * <ul>
 *   <li>가위바위보: 둘 다 고르면 승부. 비기면 다시 (최대 {@link #MAX_TIES}번, 그 뒤엔 지키는 사람 승)</li>
 *   <li>암산·넌센스 퀴즈: 보기 4개 중 먼저 맞힌 사람 승. 틀리면 그 결투에서는 더 못 고름</li>
 * </ul>
 * 모든 상태는 방 잠금(GameRoom) 안에서만 바꾼다. 시간 제한 타이머도 방 잠금만 잡는다 (다른 잠금 없음).
 */
public final class DuelManager {

    /** 미니게임 종류 */
    public enum Game {
        RPS("가위바위보"), MATH("암산"), QUIZ("넌센스 퀴즈");

        private final String label;

        Game(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** 문제 한 개 (correct는 보기 번호, 가위바위보는 -1) */
    record Question(String text, List<String> choices, int correct) {
    }

    /** 가위바위보 보기 (0 가위, 1 바위, 2 보) */
    static final List<String> RPS_CHOICES = List.of("가위", "바위", "보");
    /** 비겼을 때 다시 하는 최대 횟수 */
    static final int MAX_TIES = 3;
    /** 한 문제 시간 제한 (초) */
    static final int DEFAULT_SECONDS = 10;

    /** 넌센스 퀴즈: 문제, 정답, 오답 3개 */
    static final List<String[]> QUIZZES = List.of(
            new String[] {"세상에서 가장 뜨거운 과일은?", "천도복숭아", "용과", "열대과일", "불사과"},
            new String[] {"왕이 넘어지면?", "킹콩", "왕꽈당", "킹받네", "엎드려왕"},
            new String[] {"아몬드가 죽으면?", "다이아몬드", "아몬드봉봉", "땅콩", "호두"},
            new String[] {"소가 웃으면?", "우하하", "음매하하", "소웃음", "깔깔소"},
            new String[] {"자동차를 톡 치면?", "카톡", "빵빵", "톡톡차", "범퍼카"},
            new String[] {"깨뜨리고 칭찬받는 것은?", "기록", "유리창", "접시", "약속"},
            new String[] {"세상에서 가장 쉬운 숫자는?", "190000", "1", "0", "100"},
            new String[] {"바나나가 웃으면?", "바나나킥", "바나나우유", "바나나하하", "몽키바나나"});

    /** 모든 방이 같이 쓰는 결투 시간 제한 타이머 (데몬 스레드 하나) */
    private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "duel-timer");
        t.setDaemon(true);
        return t;
    });

    private final GameRoom room;
    private final Random random;
    private final Map<Integer, Duel> duels = new LinkedHashMap<>();
    private int nextId = 1;
    private int seconds = DEFAULT_SECONDS;
    /** 테스트용: 다음 결투의 미니게임을 정해 둠 */
    private Game forcedGame;

    /** 진행 중인 결투 하나 */
    private static final class Duel {
        final int id;
        final String attacker;
        final String defender;
        final int round;
        final Artwork artwork;
        final Game game;
        Question question;
        /** 닉네임 → 고른 보기 번호 */
        final Map<String, Integer> answers = new HashMap<>();
        int ties;
        /** 문제가 바뀔 때마다 늘림 (지난 문제의 타이머는 무시) */
        int step;
        ScheduledFuture<?> timeout;

        Duel(int id, String attacker, String defender, int round, Artwork artwork, Game game) {
            this.id = id;
            this.attacker = attacker;
            this.defender = defender;
            this.round = round;
            this.artwork = artwork;
            this.game = game;
        }

        boolean involves(String nickname) {
            return attacker.equals(nickname) || defender.equals(nickname);
        }
    }

    public DuelManager(GameRoom room, Random random) {
        this.room = Objects.requireNonNull(room, "room");
        this.random = Objects.requireNonNull(random, "random");
    }

    /**
     * {@code REQ_STEAL|target|round}: 상대가 가진 그 라운드 작품을 걸고 결투 신청.
     * 게임 중 아무 때나 쓸 수 있고, 아이템은 신청할 때 쓴다.
     */
    public void onSteal(PlayerState attacker, String target, int round) {
        synchronized (room) {
            GameState game = room.state();
            if (attacker == null || game.findPlayer(attacker.nickname()) != attacker) {
                throw new IllegalStateException("게임 중에만 쓸 수 있습니다");
            }
            if (game.phase() == Phase.WAITING || game.phase() == Phase.GAME_OVER || game.isOver()) {
                throw new IllegalStateException("게임 중에만 쓸 수 있습니다");
            }
            if (attacker.itemCount(Item.STEAL) <= 0) {
                throw new IllegalStateException("뺏기 아이템이 없습니다");
            }
            if (attacker.nickname().equals(target)) {
                throw new IllegalStateException("내 작품은 뺏을 수 없습니다");
            }
            PlayerState defender = game.findPlayer(target);
            if (defender == null) {
                throw new IllegalStateException("게임에 없는 사람입니다");
            }
            List<Artwork> deck = game.deck();
            if (round < 1 || round > deck.size() || round > game.round()) {
                throw new IllegalStateException("없는 작품입니다");
            }
            Artwork artwork = deck.get(round - 1);
            if (!defender.owns(artwork)) {
                throw new IllegalStateException(target + "님이 가진 작품이 아닙니다");
            }
            for (Duel d : duels.values()) {
                if (d.involves(attacker.nickname()) || d.involves(target)) {
                    throw new IllegalStateException("이미 결투 중인 사람이 있습니다");
                }
            }
            if (!attacker.consumeItem(Item.STEAL)) {
                throw new IllegalStateException("뺏기 아이템이 없습니다");
            }
            room.sendTo(attacker.nickname(), InfoController.itemsMessage(attacker));

            Game kind = forcedGame != null ? forcedGame : Game.values()[random.nextInt(Game.values().length)];
            forcedGame = null;
            Duel duel = new Duel(nextId++, attacker.nickname(), target, round, artwork, kind);
            duels.put(duel.id, duel);
            ask(duel, newQuestion(kind, 0));
        }
    }

    /** {@code REQ_DUEL_ANSWER|duelId|choice} */
    public void onAnswer(PlayerState player, int duelId, int choice) {
        synchronized (room) {
            Duel duel = duels.get(duelId);
            if (player == null || duel == null) {
                throw new IllegalStateException("끝났거나 없는 결투입니다");
            }
            String name = player.nickname();
            if (!duel.involves(name)) {
                throw new IllegalStateException("결투 중인 사람만 고를 수 있습니다");
            }
            if (choice < 0 || choice >= duel.question.choices().size()) {
                throw new IllegalStateException("없는 보기입니다");
            }
            if (duel.answers.containsKey(name)) {
                throw new IllegalStateException("이미 골랐습니다");
            }
            duel.answers.put(name, choice);

            if (duel.game == Game.RPS) {
                if (duel.answers.size() == 2) {
                    resolveRps(duel);
                }
                return;
            }
            // 암산·퀴즈: 먼저 맞힌 사람 승, 둘 다 틀리면 지키는 사람 승
            if (choice == duel.question.correct()) {
                finish(duel, name, name + "님이 먼저 맞혔습니다 (정답: " + correctText(duel) + ")");
            } else if (duel.answers.size() == 2) {
                finish(duel, duel.defender, "둘 다 틀렸습니다 (정답: " + correctText(duel) + ")");
            }
        }
    }

    /** 게임이 끝나거나 멈출 때: 진행 중인 결투를 모두 취소 (작품은 그대로) */
    public void cancelAll(String reason) {
        synchronized (room) {
            for (Duel duel : new ArrayList<>(duels.values())) {
                cancel(duel, reason, false);
            }
        }
    }

    /** 결투 중인 사람이 나갔을 때: 그 결투만 취소, 공격한 사람이 남아 있으면 아이템을 돌려준다 */
    public void onPlayerLeft(String nickname) {
        synchronized (room) {
            for (Duel duel : new ArrayList<>(duels.values())) {
                if (duel.involves(nickname)) {
                    cancel(duel, nickname + "님이 나가서 결투가 취소되었습니다", !duel.attacker.equals(nickname));
                }
            }
        }
    }

    /** 진행 중인 결투 수 */
    public int activeDuels() {
        synchronized (room) {
            return duels.size();
        }
    }

    /** 테스트용: 다음 결투의 미니게임 */
    void forceNextGame(Game game) {
        forcedGame = game;
    }

    /** 테스트용: 시간 제한 (초) */
    void setSeconds(int seconds) {
        this.seconds = seconds;
    }

    // ===== 내부 =====

    private void ask(Duel duel, Question question) {
        duel.question = question;
        duel.answers.clear();
        duel.step++;
        if (duel.timeout != null) {
            duel.timeout.cancel(false);
        }
        int step = duel.step;
        duel.timeout = TIMER.schedule(() -> onTimeout(duel.id, step), seconds, TimeUnit.SECONDS);
        room.broadcast(Message.of(Protocol.DUEL_START, duel.id, duel.game.name(), duel.attacker, duel.defender,
                duel.round, duel.artwork.title(), question.text(),
                String.join(Protocol.LIST_SEPARATOR, question.choices()), seconds));
    }

    private void onTimeout(int duelId, int step) {
        synchronized (room) {
            Duel duel = duels.get(duelId);
            if (duel == null || duel.step != step) {
                return;
            }
            if (duel.game == Game.RPS && duel.answers.size() == 1) {
                String only = duel.answers.keySet().iterator().next();
                finish(duel, only, "시간 초과, 고른 사람만 있어서 " + only + "님 승");
            } else {
                finish(duel, duel.defender, "시간 초과, " + duel.defender + "님이 작품을 지켰습니다");
            }
        }
    }

    private void resolveRps(Duel duel) {
        int a = duel.answers.get(duel.attacker);
        int d = duel.answers.get(duel.defender);
        String shown = duel.attacker + " " + RPS_CHOICES.get(a) + " : " + RPS_CHOICES.get(d) + " " + duel.defender;
        if (a == d) {
            duel.ties++;
            if (duel.ties >= MAX_TIES) {
                finish(duel, duel.defender, shown + ", " + MAX_TIES + "번 비겨서 " + duel.defender + "님이 지켰습니다");
            } else {
                ask(duel, new Question("비겼습니다 (" + shown + "). 다시! (" + duel.ties + "/" + MAX_TIES + ")",
                        RPS_CHOICES, -1));
            }
            return;
        }
        // 가위(0) < 바위(1) < 보(2) < 가위(0)
        boolean attackerWins = (a - d + 3) % 3 == 1;
        finish(duel, attackerWins ? duel.attacker : duel.defender, shown);
    }

    private void finish(Duel duel, String winner, String text) {
        duels.remove(duel.id);
        if (duel.timeout != null) {
            duel.timeout.cancel(false);
        }
        String result = text;
        if (winner.equals(duel.attacker)) {
            GameState game = room.state();
            PlayerState attacker = game.findPlayer(duel.attacker);
            PlayerState defender = game.findPlayer(duel.defender);
            if (attacker != null && defender != null && defender.removeArtwork(duel.artwork)) {
                attacker.addArtwork(duel.artwork);
                result = text + ". " + duel.attacker + "님이 「" + duel.artwork.title() + "」을(를) 가져갑니다!";
            } else {
                winner = duel.defender;
                result = text + ". 작품이 이미 없어서 그대로입니다";
            }
        } else {
            result = text + ". " + duel.defender + "님이 「" + duel.artwork.title() + "」을(를) 지켰습니다";
        }
        room.broadcast(Message.of(Protocol.DUEL_RESULT, duel.id, winner, duel.attacker, duel.defender,
                duel.round, result));
    }

    private void cancel(Duel duel, String reason, boolean refund) {
        duels.remove(duel.id);
        if (duel.timeout != null) {
            duel.timeout.cancel(false);
        }
        if (refund) {
            PlayerState attacker = room.state().findPlayer(duel.attacker);
            if (attacker != null) {
                attacker.refundItem(Item.STEAL);
                room.sendTo(attacker.nickname(), InfoController.itemsMessage(attacker));
            }
        }
        room.broadcast(Message.of(Protocol.DUEL_RESULT, duel.id, Protocol.NONE, duel.attacker, duel.defender,
                duel.round, reason));
    }

    private String correctText(Duel duel) {
        return duel.question.choices().get(duel.question.correct());
    }

    /** 미니게임 문제 만들기 */
    Question newQuestion(Game game, int ties) {
        return switch (game) {
            case RPS -> new Question("가위바위보! 하나를 고르세요", RPS_CHOICES, -1);
            case MATH -> mathQuestion();
            case QUIZ -> quizQuestion();
        };
    }

    private Question mathQuestion() {
        int answer;
        String text;
        switch (random.nextInt(3)) {
            case 0 -> {
                int a = 12 + random.nextInt(78);
                int b = 12 + random.nextInt(78);
                answer = a + b;
                text = a + " + " + b + " = ?";
            }
            case 1 -> {
                int a = 50 + random.nextInt(50);
                int b = 11 + random.nextInt(39);
                answer = a - b;
                text = a + " - " + b + " = ?";
            }
            default -> {
                int a = 3 + random.nextInt(7);
                int b = 11 + random.nextInt(9);
                answer = a * b;
                text = a + " × " + b + " = ?";
            }
        }
        List<Integer> values = new ArrayList<>(List.of(answer));
        int[] offsets = {1, -1, 2, -2, 10, -10, 9, 11};
        while (values.size() < 4) {
            int v = answer + offsets[random.nextInt(offsets.length)];
            if (v >= 0 && !values.contains(v)) {
                values.add(v);
            }
        }
        Collections.shuffle(values, random);
        List<String> choices = values.stream().map(String::valueOf).toList();
        return new Question(text, choices, values.indexOf(answer));
    }

    private Question quizQuestion() {
        String[] q = QUIZZES.get(random.nextInt(QUIZZES.size()));
        List<String> choices = new ArrayList<>(List.of(q[1], q[2], q[3], q[4]));
        Collections.shuffle(choices, random);
        return new Question(q[0], List.copyOf(choices), choices.indexOf(q[1]));
    }
}
