package liarauction.common;

import java.util.Objects;

/** 네트워크 전송용 16×16 픽셀 그림. 0은 빈 칸이고 1~6은 팔레트 색이다. */
public record PixelDrawing(String pixels) {
    public static final int SIZE = 16;
    public static final String BLANK = "0".repeat(SIZE * SIZE);
    public PixelDrawing {
        Objects.requireNonNull(pixels, "pixels");
        if (pixels.length() != SIZE * SIZE || !pixels.chars().allMatch(c -> c >= '0' && c <= '6')) {
            throw new IllegalArgumentException("그림 데이터가 올바르지 않습니다");
        }
    }

    public int paintedPixels() {
        return (int) pixels.chars().filter(c -> c != '0').count();
    }
}
