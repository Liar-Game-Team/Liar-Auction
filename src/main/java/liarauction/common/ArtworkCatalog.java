package liarauction.common;

import java.util.List;

/** 클라이언트에도 공개되는 작품 이름과 작가. 진위와 가치는 포함하지 않는다. */
public final class ArtworkCatalog {
    public record Entry(String title, String artist) { }

    public static final List<Entry> ENTRIES = List.of(
            new Entry("달빛 아래 항구", "서하린"),
            new Entry("비 내리는 거리", "정이안"),
            new Entry("황금빛 들판", "윤서우"),
            new Entry("붉은 산의 저녁", "한도윤"),
            new Entry("유리병 속 꽃", "강지안"),
            new Entry("푸른 찻잔", "오유진"),
            new Entry("오래된 시계", "차시온"),
            new Entry("창가의 과일", "문하율"),
            new Entry("숲속의 오두막", "배서진"),
            new Entry("안개 낀 호수", "류지후"),
            new Entry("눈 덮인 마을", "남수아"),
            new Entry("노을 속 등대", "신하람"),
            new Entry("빛의 조각", "고다온"),
            new Entry("색채의 노래", "이로운"),
            new Entry("고요한 파동", "조은결"),
            new Entry("기억의 정원", "임가온"));

    /** 브레이크타임 투표로 뽑힌 플레이어 그림의 작품 번호 (목록 작품과 겹치지 않음) */
    public static final int PLAYER_ARTWORK_ID = ENTRIES.size() + 1;

    /** 플레이어가 그린 작품인지 (작가가 지금 함께 게임 중인 사람) */
    public static boolean isPlayerArtwork(Artwork artwork) {
        return artwork != null && artwork.id() == PLAYER_ARTWORK_ID;
    }

    private ArtworkCatalog() { }
}
