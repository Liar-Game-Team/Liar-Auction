package liarauction.common;

import java.util.List;

/** 클라이언트에도 공개되는 작품 이름과 작가. 진위와 가치는 포함하지 않는다. */
public final class ArtworkCatalog {
    public record Entry(String title, String artist) { }

    public static final List<Entry> ENTRIES = List.of(
            new Entry("바위 위의 도시", "고야"),
            new Entry("농가가 있는 모랫길", "얀 판 호이언"),
            new Entry("사이프러스가 있는 밀밭", "반 고흐"),
            new Entry("톨레도 풍경", "엘 그레코"),
            new Entry("해바라기", "반 고흐"),
            new Entry("꽃병의 꽃다발", "반 고흐"),
            new Entry("붓꽃", "반 고흐"),
            new Entry("멜론과 꽃병이 있는 정물", "드 그롤리에"),
            new Entry("물가의 시골 저택", "얀 판 호이언"),
            new Entry("펠퀴스 문", "얀 판 호이언"),
            new Entry("하를럼 풍경", "얀 판 호이언"),
            new Entry("강가의 성", "얀 판 호이언"),
            new Entry("성 요한의 환시", "엘 그레코"),
            new Entry("발코니의 마하들", "고야"),
            new Entry("목자들의 경배", "엘 그레코"),
            new Entry("소크라테스의 죽음", "자크 루이 다비드"));

    /** 브레이크타임 투표로 뽑힌 플레이어 그림의 작품 번호 (목록 작품과 겹치지 않음) */
    public static final int PLAYER_ARTWORK_ID = ENTRIES.size() + 1;

    /** 플레이어가 그린 작품인지 (작가가 지금 함께 게임 중인 사람) */
    public static boolean isPlayerArtwork(Artwork artwork) {
        return artwork != null && artwork.id() == PLAYER_ARTWORK_ID;
    }

    private ArtworkCatalog() { }
}
