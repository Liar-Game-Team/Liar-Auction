package liarauction.common;

import java.util.Map;

/**
 * 클라이언트·서버가 주고받는 메시지 이름과 인자 개수.
 *
 * <p>한 줄에 메시지 하나, {@code COMMAND|ARG1|ARG2...} 형식이다.
 * 인자 안의 {@code |}, {@code \}, 줄바꿈은 {@link Message}가 이스케이프한다.
 * 메시지를 추가·변경할 때는 README 프로토콜 표도 같이 고친다.
 */
public final class Protocol {

    private Protocol() {
    }

    /** 구분자. */
    public static final char DELIMITER = '|';
    /** 인자 하나에 값 여러 개를 담을 때 쓰는 구분자 (닉네임·방 이름에는 쓸 수 없다) */
    public static final String LIST_SEPARATOR = ",";
    /** {@link #ROOM_LIST}에서 방과 방을 나누는 구분자 (방 이름에는 쓸 수 없다) */
    public static final String ROOM_SEPARATOR = ";";

    // ===== Client -> Server =====

    /** {@code REQ_LOGIN|nickname} 대기실 입장, 닉네임 등록 */
    public static final String REQ_LOGIN = "REQ_LOGIN";
    /** {@code REQ_CHAT|message} 협상 채팅 */
    public static final String REQ_CHAT = "REQ_CHAT";
    /** {@code REQ_BID|increment} 현재가에 더할 금액 (10 / 50 / 100) */
    public static final String REQ_BID = "REQ_BID";
    /** {@code REQ_USE_ITEM|item} 공개 단계에서 아이템 사용 */
    public static final String REQ_USE_ITEM = "REQ_USE_ITEM";
    /** {@code REQ_ROOM_LIST} 방 목록 다시 받기 (목록은 바뀔 때마다 자동으로도 온다) */
    public static final String REQ_ROOM_LIST = "REQ_ROOM_LIST";
    /** {@code REQ_CREATE_ROOM|name|maxPlayers|password} 방 만들기, 만든 사람이 방장. 비밀번호가 빈 문자열이면 공개방 */
    public static final String REQ_CREATE_ROOM = "REQ_CREATE_ROOM";
    /** {@code REQ_JOIN_ROOM|roomId|password} 방 들어가기 (공개방이면 비밀번호는 빈 문자열) */
    public static final String REQ_JOIN_ROOM = "REQ_JOIN_ROOM";
    /** {@code REQ_QUICK_JOIN} 자리가 남은 대기 중 공개방에 바로 들어가기 */
    public static final String REQ_QUICK_JOIN = "REQ_QUICK_JOIN";
    /** {@code REQ_LEAVE_ROOM} 방 나가기, 방 목록으로 */
    public static final String REQ_LEAVE_ROOM = "REQ_LEAVE_ROOM";
    /** {@code REQ_READY|true or false} 방에서 준비 / 준비 취소 (방장은 필요 없음) */
    public static final String REQ_READY = "REQ_READY";
    /** {@code REQ_START} 방장만, 2명 이상이고 나머지가 모두 준비했을 때 게임 시작 */
    public static final String REQ_START = "REQ_START";
    /** {@code REQ_STEAL|target|round} 뺏기 아이템: target이 가진 round 라운드 작품을 걸고 결투 신청 (게임 중 아무 때나) */
    public static final String REQ_STEAL = "REQ_STEAL";
    /** {@code REQ_DUEL_ANSWER|duelId|choice} 결투 미니게임에서 보기 고르기 (0부터) */
    public static final String REQ_DUEL_ANSWER = "REQ_DUEL_ANSWER";
    /** {@code REQ_CHARACTER|species|color} 대기실에서 캐릭터 고르기 ({@link Avatar}), 준비 전에만 */
    public static final String REQ_CHARACTER = "REQ_CHARACTER";
    /** {@code REQ_RETURN_ROOM} 게임이 끝난 뒤 경매장에서 결과를 보다가 같은 방 대기실로 돌아가기 */
    public static final String REQ_RETURN_ROOM = "REQ_RETURN_ROOM";
    /** {@code REQ_DRAWING|pixels} 16×16 픽셀 그림 제출 */
    public static final String REQ_DRAWING = "REQ_DRAWING";
    /** {@code REQ_DRAWING_VOTE|artist} 투표할 작품의 제출자 */
    public static final String REQ_DRAWING_VOTE = "REQ_DRAWING_VOTE";

    // ===== Server -> Client =====

    /** {@code LOGIN_OK|nickname} 로그인 성공, 방 목록 화면으로 */
    public static final String LOGIN_OK = "LOGIN_OK";
    /** {@code LOGIN_FAIL|reason} 로그인 실패 (닉네임 중복, 방 가득 참, 게임 진행 중 등) */
    public static final String LOGIN_FAIL = "LOGIN_FAIL";
    /**
     * {@code ROOM_LIST|rooms} 방 목록 (방 목록 화면에 있는 사람에게). 방마다
     * {@code id,name,count,maxPlayers,locked,playing}을 {@link #LIST_SEPARATOR}로 잇고,
     * 방과 방은 {@link #ROOM_SEPARATOR}로 잇는다. 방이 없으면 빈 문자열
     */
    public static final String ROOM_LIST = "ROOM_LIST";
    /** {@code ROOM_JOINED|roomId|name|maxPlayers|locked} 방에 들어감 (만들거나 들어가거나 빠른 입장) */
    public static final String ROOM_JOINED = "ROOM_JOINED";
    /** {@code ROOM_LEFT} 방에서 나와 방 목록 화면으로 */
    public static final String ROOM_LEFT = "ROOM_LEFT";
    /**
     * {@code ROOM_STATE|host|players|readyPlayers|viewingResults|characters} 방 대기 상태. 입장·퇴장·준비가 바뀔 때마다,
     * 게임이 끝난 뒤 "대기실로"를 누를 때 전송 (아직 결과를 보고 있는 사람에게는 보내지 않음).
     * 목록은 모두 입장 순서대로 {@link #LIST_SEPARATOR}로 이은 닉네임 (없으면 빈 문자열),
     * viewingResults는 아직 경매장에서 지난 게임 결과를 보고 있는 사람,
     * characters는 players와 같은 순서의 캐릭터 ({@link Avatar}, 예: {@code BEAR:0,CAT:3})
     */
    public static final String ROOM_STATE = "ROOM_STATE";
    /**
     * {@code GAME_START|players|startCash|totalRounds|characters} 게임 시작. players는 입장 순서대로 쉼표로 이은 닉네임,
     * characters는 같은 순서의 캐릭터
     */
    public static final String GAME_START = "GAME_START";
    /** {@code BROADCAST_CHAT|sender|message} 채팅. 방 목록 화면이면 방 목록에 있는 사람끼리, 방 안이면 그 방 사람끼리 */
    public static final String BROADCAST_CHAT = "BROADCAST_CHAT";
    /** {@code START_ROUND|roundNum|title|artist|startPrice} 라운드 시작, 작품 공개 */
    public static final String START_ROUND = "START_ROUND";
    /** {@code PHASE|phaseName|seconds} 단계 전환 ({@link Phase} 이름), 남은 시간 */
    public static final String PHASE = "PHASE";
    /** {@code ITEMS|certificates|jammers|steals} 아이템 보유 수 */
    public static final String ITEMS = "ITEMS";
    /**
     * {@code DUEL_START|duelId|game|attacker|defender|round|title|question|choices|seconds} 결투 문제 (모두에게, 결투하는 두 사람만 고름).
     * game은 RPS(가위바위보)·MATH(암산)·QUIZ(넌센스 퀴즈), choices는 쉼표로 이은 보기. 가위바위보가 비기면 같은 duelId로 다시 옴
     */
    public static final String DUEL_START = "DUEL_START";
    /**
     * {@code DUEL_RESULT|duelId|winner|attacker|defender|round|text} 결투 결과 (모두에게).
     * winner가 attacker면 그 라운드 작품이 attacker에게 넘어감, 취소되면 winner = {@link #NONE}
     */
    public static final String DUEL_RESULT = "DUEL_RESULT";
    /** {@code ITEM_RESULT|item|infoText} 개인 아이템 사용 결과 */
    public static final String ITEM_RESULT = "ITEM_RESULT";
    /** {@code MISSION|text} 브레이크타임의 히든 미션, 본인에게만 1인당 1개 */
    public static final String MISSION = "MISSION";
    /** {@code RUMOR|infoText} 플레이어별 소문 */
    public static final String RUMOR = "RUMOR";
    /** {@code UPDATE_BID|highestBidder|currentPrice} 실시간 입찰 갱신 */
    public static final String UPDATE_BID = "UPDATE_BID";
    /** {@code BID_REJECT|reason} 입찰 거부 (현금 부족 등) */
    public static final String BID_REJECT = "BID_REJECT";
    /** {@code ROUND_END|winner|price} 낙찰 결과, 유찰이면 winner = {@link #NONE} */
    public static final String ROUND_END = "ROUND_END";
    /** {@code UPDATE_CASH|nickname|cash} 내 현금 변경, 본인에게만 (다른 사람 현금은 게임 중 비공개) */
    public static final String UPDATE_CASH = "UPDATE_CASH";
    /** {@code PLAYER_LEFT|nickname} 게임 중 플레이어 접속 끊김. 2명 이상 남으면 게임은 계속된다 */
    public static final String PLAYER_LEFT = "PLAYER_LEFT";
    /**
     * {@code RESULT_PLAYER|rank|nickname|cash|artworkValue|artworkCount|bonus|total|mission|missionSuccess}
     * 최종 순위 한 줄 (순위 순서대로, 같은 점수는 같은 순위). 모두 보낸 뒤 {@link #GAME_OVER}
     */
    public static final String RESULT_PLAYER = "RESULT_PLAYER";
    /** {@code RESULT_ARTWORK|round|title|artist|grade|value|owner} 작품 진위 공개 한 줄 (유찰이면 owner = 유찰) */
    public static final String RESULT_ARTWORK = "RESULT_ARTWORK";
    /**
     * {@code GAME_OVER|winner|details} 최종 결과 (결과 줄을 다 보낸 뒤), 1등이 여러 명이면 winner = {@link #DRAW}.
     * 받은 뒤에도 경매장에 남아 채팅할 수 있고, {@link #REQ_RETURN_ROOM} 또는 {@link #REQ_LEAVE_ROOM}으로 나간다
     */
    public static final String GAME_OVER = "GAME_OVER";
    /** {@code ERROR|reason} 잘못된 요청 등 */
    public static final String ERROR = "ERROR";
    /** {@code DRAWING_VOTE_START|count} 투표 시작과 후보 수 */
    public static final String DRAWING_VOTE_START = "DRAWING_VOTE_START";
    /** {@code DRAWING_CANDIDATE|artist|pixels} 투표 후보 */
    public static final String DRAWING_CANDIDATE = "DRAWING_CANDIDATE";
    /** {@code DRAWING_RESULT|text} 제출·투표 확인 또는 결과 */
    public static final String DRAWING_RESULT = "DRAWING_RESULT";
    /** {@code ROUND_DRAWING|roundNum|pixels} 선정된 그림의 공개 이미지 */
    public static final String ROUND_DRAWING = "ROUND_DRAWING";

    /**
     * {@code PING} 연결 확인 (양방향, {@link #PING_SECONDS}초마다). 받는 쪽은 무시한다.
     * {@link #TIMEOUT_SECONDS}초 동안 아무것도 받지 못하면 연결이 끊긴 것으로 본다 (랜선이 빠진 경우 등, #114)
     */
    public static final String PING = "PING";
    public static final int PING_SECONDS = 5;
    public static final int TIMEOUT_SECONDS = 20;

    // ===== 인자 값 =====

    /** 유찰 (낙찰자 없음) */
    public static final String NONE = "NONE";
    /** 무승부 */
    public static final String DRAW = "DRAW";

    private static final Map<String, Integer> ARG_COUNTS = Map.ofEntries(
            Map.entry(REQ_LOGIN, 1),
            Map.entry(REQ_CHAT, 1),
            Map.entry(REQ_BID, 1),
            Map.entry(REQ_USE_ITEM, 1),
            Map.entry(REQ_ROOM_LIST, 0),
            Map.entry(REQ_CREATE_ROOM, 3),
            Map.entry(REQ_JOIN_ROOM, 2),
            Map.entry(REQ_QUICK_JOIN, 0),
            Map.entry(REQ_LEAVE_ROOM, 0),
            Map.entry(REQ_READY, 1),
            Map.entry(REQ_START, 0),
            Map.entry(REQ_RETURN_ROOM, 0),
            Map.entry(REQ_CHARACTER, 2),
            Map.entry(REQ_STEAL, 2),
            Map.entry(REQ_DUEL_ANSWER, 2),
            Map.entry(REQ_DRAWING, 1),
            Map.entry(REQ_DRAWING_VOTE, 1),
            Map.entry(LOGIN_OK, 1),
            Map.entry(LOGIN_FAIL, 1),
            Map.entry(ROOM_LIST, 1),
            Map.entry(ROOM_JOINED, 4),
            Map.entry(ROOM_LEFT, 0),
            Map.entry(ROOM_STATE, 5),
            Map.entry(GAME_START, 4),
            Map.entry(BROADCAST_CHAT, 2),
            Map.entry(START_ROUND, 4),
            Map.entry(PHASE, 2),
            Map.entry(ITEMS, 3),
            Map.entry(DUEL_START, 9),
            Map.entry(DUEL_RESULT, 6),
            Map.entry(ITEM_RESULT, 2),
            Map.entry(RUMOR, 1),
            Map.entry(MISSION, 1),
            Map.entry(UPDATE_BID, 2),
            Map.entry(BID_REJECT, 1),
            Map.entry(ROUND_END, 2),
            Map.entry(UPDATE_CASH, 2),
            Map.entry(PLAYER_LEFT, 1),
            Map.entry(RESULT_PLAYER, 9),
            Map.entry(RESULT_ARTWORK, 6),
            Map.entry(GAME_OVER, 2),
            Map.entry(DRAWING_VOTE_START, 1),
            Map.entry(DRAWING_CANDIDATE, 2),
            Map.entry(DRAWING_RESULT, 1),
            Map.entry(ROUND_DRAWING, 2),
            Map.entry(ERROR, 1),
            Map.entry(PING, 0));

    /** 정의된 메시지인지. */
    public static boolean isKnown(String command) {
        return ARG_COUNTS.containsKey(command);
    }

    /** 메시지의 인자 개수, 모르는 메시지면 -1. */
    public static int argCount(String command) {
        return ARG_COUNTS.getOrDefault(command, -1);
    }
}
