package liarauction.common;

import java.util.ArrayList;
import java.util.List;

/**
 * 참가자 캐릭터 (#75): 동물 종류 + 털 색 번호. 대기실에서 고르고 게임 화면 자리에 그려진다.
 * 프로토콜에서는 {@code 종류:색} (예: {@code CAT:3})으로 쓰고, 여러 명이면 쉼표로 잇는다.
 */
public record Avatar(Species species, int color) {

    /** 털 색 개수 (색 번호는 0부터) */
    public static final int COLORS = 6;

    /** 동물 종류 */
    public enum Species {
        BEAR("곰"), CAT("고양이"), DOG("강아지"), RABBIT("토끼"), FOX("여우");

        private final String label;

        Species(String label) {
            this.label = label;
        }

        /** 화면 표시용 이름 */
        public String label() {
            return label;
        }
    }

    public Avatar {
        if (species == null) {
            throw new IllegalArgumentException("동물 종류가 없습니다");
        }
        if (color < 0 || color >= COLORS) {
            throw new IllegalArgumentException("색 번호는 0~" + (COLORS - 1) + " 입니다");
        }
    }

    /** 고르지 않은 사람의 기본 캐릭터 (예전 그림과 같은 곰, 색은 입장 순서대로) */
    public static Avatar defaultFor(int index) {
        return new Avatar(Species.BEAR, Math.floorMod(index, COLORS));
    }

    /** {@code CAT:3} → 캐릭터. 형식이 틀리면 {@link IllegalArgumentException} */
    public static Avatar parse(String text) {
        String[] parts = text.split(":", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("캐릭터 형식이 틀렸습니다: " + text);
        }
        try {
            return new Avatar(Species.valueOf(parts[0]), Integer.parseInt(parts[1]));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("캐릭터 형식이 틀렸습니다: " + text, e);
        }
    }

    /** 쉼표로 이은 목록 → 캐릭터 목록 (빈 문자열이면 빈 목록) */
    public static List<Avatar> parseList(String text) {
        List<Avatar> list = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return list;
        }
        for (String part : text.split(Protocol.LIST_SEPARATOR)) {
            list.add(parse(part));
        }
        return list;
    }

    /** 캐릭터 목록 → 쉼표로 이은 문자열 */
    public static String join(List<Avatar> avatars) {
        List<String> parts = new ArrayList<>(avatars.size());
        for (Avatar a : avatars) {
            parts.add(a.toString());
        }
        return String.join(Protocol.LIST_SEPARATOR, parts);
    }

    @Override
    public String toString() {
        return species.name() + ":" + color;
    }
}
