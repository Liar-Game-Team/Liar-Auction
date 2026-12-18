package liarauction.server.auction;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import liarauction.common.PixelDrawing;

/** 방 잠금 안에서만 접근하는 그림 제출·투표 상태. */
final class DrawingVote {
    record Selection(String artist, PixelDrawing drawing) { }
    record Result(boolean revote, Selection selection) { }

    private final Map<String, PixelDrawing> drawings = new LinkedHashMap<>();
    private final Map<String, String> votes = new LinkedHashMap<>();
    private final Random random;
    private List<String> candidates = List.of();
    private int attempt;

    DrawingVote(Random random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    void submit(String artist, PixelDrawing drawing) {
        Objects.requireNonNull(artist, "artist");
        Objects.requireNonNull(drawing, "drawing");
        if (attempt != 0) {
            throw new IllegalStateException("그림 제출 시간이 끝났습니다");
        }
        if (drawing.pixels().equals(PixelDrawing.BLANK)) {
            throw new IllegalArgumentException("그림을 그린 후 제출해 주세요");
        }
        drawings.put(artist, drawing);
    }

    int submittedCount() {
        return drawings.size();
    }

    Map<String, PixelDrawing> beginVoting() {
        if (attempt == 0) {
            candidates = List.copyOf(drawings.keySet());
        } else if (attempt != 1) {
            throw new IllegalStateException("투표를 다시 시작할 수 없습니다");
        }
        attempt++;
        votes.clear();
        Map<String, PixelDrawing> result = new LinkedHashMap<>();
        for (String candidate : candidates) {
            result.put(candidate, drawings.get(candidate));
        }
        return result;
    }

    void vote(String voter, String artist) {
        if (attempt < 1 || attempt > 2 || !candidates.contains(artist)) {
            throw new IllegalArgumentException("투표할 수 없는 작품입니다");
        }
        votes.put(voter, artist);
    }

    Result finishVoting() {
        if (attempt < 1 || attempt > 2) {
            throw new IllegalStateException("진행 중인 투표가 없습니다");
        }
        if (votes.isEmpty()) {
            return new Result(false, null);
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String candidate : candidates) {
            counts.put(candidate, 0);
        }
        votes.values().forEach(candidate -> counts.computeIfPresent(candidate, (key, count) -> count + 1));
        int maximum = counts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<String> winners = new ArrayList<>();
        counts.forEach((candidate, count) -> {
            if (count == maximum) {
                winners.add(candidate);
            }
        });
        if (winners.size() > 1 && attempt == 1) {
            candidates = List.copyOf(winners);
            return new Result(true, null);
        }
        String winner = winners.get(random.nextInt(winners.size()));
        return new Result(false, new Selection(winner, drawings.get(winner)));
    }

    /** 이번 투표에서 투표한 사람 수 */
    int voteCount() {
        return votes.size();
    }

    void removePlayer(String nickname) {
        drawings.remove(nickname);
        votes.remove(nickname);
        votes.values().removeIf(nickname::equals);
        candidates = candidates.stream().filter(name -> !name.equals(nickname)).toList();
    }
}
