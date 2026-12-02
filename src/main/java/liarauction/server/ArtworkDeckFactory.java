package liarauction.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import liarauction.common.Artwork;
import liarauction.common.ArtworkCatalog;
import liarauction.common.GameConfig;
import liarauction.common.Grade;

/** Creates the server-side artwork deck for one game. */
public final class ArtworkDeckFactory {

    private ArtworkDeckFactory() {
    }

    /** 기본 8장 덱 (2~4명) */
    public static List<Artwork> createDeck() {
        return createDeck(GameConfig.BASE_ROUNDS);
    }

    /**
     * 16개의 공개 작품 중 라운드 수만큼 뽑고 매 게임 등급을 무작위로 배정한다.
     * 8 / 10 / 12장의 등급 구성은 각각 명작 2 / 2 / 3, 보통 3 / 4 / 5,
     * 가짜 3 / 4 / 4이다.
     *
     * @throws IllegalArgumentException 지원하지 않는 라운드 수일 때
     */
    public static List<Artwork> createDeck(int rounds) {
        return createDeck(rounds, ThreadLocalRandom.current());
    }

    static List<Artwork> createDeck(int rounds, Random random) {
        Objects.requireNonNull(random, "random");
        if (rounds != 8 && rounds != 10 && rounds != 12) {
            throw new IllegalArgumentException("라운드 수는 8, 10, 12 중 하나여야 합니다: " + rounds);
        }
        List<Grade> grades = new ArrayList<>(rounds);
        for (Grade grade : Grade.values()) {
            for (int i = 0; i < grade.count(); i++) {
                grades.add(grade);
            }
        }
        Grade[] extra = {Grade.NORMAL, Grade.FAKE, Grade.MASTERPIECE};
        for (int i = 0; grades.size() < rounds; i++) {
            grades.add(extra[i % extra.length]);
        }

        List<ArtworkCatalog.Entry> entries = new ArrayList<>(ArtworkCatalog.ENTRIES);
        Collections.shuffle(entries, random);
        Collections.shuffle(grades, random);
        List<Artwork> deck = new ArrayList<>(rounds);
        for (int i = 0; i < rounds; i++) {
            ArtworkCatalog.Entry entry = entries.get(i);
            int id = ArtworkCatalog.ENTRIES.indexOf(entry) + 1;
            Grade grade = grades.get(i);
            deck.add(new Artwork(id, entry.title(), entry.artist(), grade, randomValue(grade, random)));
        }
        Collections.shuffle(deck, random);
        return List.copyOf(deck);
    }

    private static int randomValue(Grade grade, Random random) {
        int range = grade.maxValue() - grade.minValue() + 1;
        return grade.minValue() + random.nextInt(range);
    }
}
