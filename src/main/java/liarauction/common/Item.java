package liarauction.common;

/** Consumable items available to each player during the reveal phase. */
public enum Item {
    CERTIFICATE,
    JAMMER,
    /** 경매품 뺏기 (#50): 아무 때나, 상대 작품 하나를 걸고 미니게임 결투 */
    STEAL;

    public static Item parse(String value) {
        try {
            return valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("알 수 없는 아이템: " + value, e);
        }
    }
}
