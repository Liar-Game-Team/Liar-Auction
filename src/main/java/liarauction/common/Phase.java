package liarauction.common;

/**
 * 라운드 단계. 순서: 공개 → 소문 → 협상 → 경매.
 * 총 라운드의 절반이 끝나면 브레이크타임과 작품 투표가 진행된다.
 * {@code PHASE} 메시지의 {@code phaseName}은 이 enum의 {@link #name()}이다.
 */
public enum Phase {
    /** 게임 시작 전 (상대 대기) */
    WAITING("대기", 0),
    REVEAL("공개", 10),
    RUMOR("소문", 5),
    NEGOTIATION("협상", 30),
    /** 최대 시간. 입찰이 끊기면 {@link GameConfig#BID_IDLE_SECONDS} 뒤 낙찰 */
    AUCTION("경매", 20),
    BREAK_TIME("브레이크타임", 60),
    BREAK_VOTE("작품 투표", 30),
    /** 게임 종료 */
    GAME_OVER("종료", 0);

    private final String label;
    private final int seconds;

    Phase(String label, int seconds) {
        this.label = label;
        this.seconds = seconds;
    }

    /** 화면 표시용 이름 */
    public String label() {
        return label;
    }

    /** 기본 진행 시간(초) */
    public int seconds() {
        return seconds;
    }

    /** 라운드 안에서 다음 단계. 경매 다음은 null (결과 표시 후 다음 라운드 또는 종료). */
    public Phase nextInRound() {
        return switch (this) {
            case REVEAL -> RUMOR;
            case RUMOR -> NEGOTIATION;
            case NEGOTIATION -> AUCTION;
            default -> null;
        };
    }
}
