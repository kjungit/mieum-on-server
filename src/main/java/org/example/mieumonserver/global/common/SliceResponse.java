package org.example.mieumonserver.global.common;

import java.util.List;
import java.util.function.Function;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;

/**
 * 계속 늘어나는 목록의 한 페이지(기획서 v1 §11.1 이슈#16). 전체 개수를 세지 않는 slice 방식이다 — 앱·웹은
 * "더 보기"만 하면 되고, 개수를 세는 COUNT 쿼리를 매번 돌릴 이유가 없다.
 */
public record SliceResponse<T>(List<T> items, boolean hasNext) {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public static <T> SliceResponse<T> of(List<T> items, boolean hasNext) {
        return new SliceResponse<>(items, hasNext);
    }

    public static <E, T> SliceResponse<T> from(Slice<E> slice, Function<E, T> mapper) {
        return new SliceResponse<>(slice.getContent().stream().map(mapper).toList(), slice.hasNext());
    }

    /**
     * 요청 파라미터를 검증해 {@link Pageable}로 만든다. {@code page}는 0부터 센다. {@code size}가 상한을 넘으면
     * 에러 대신 상한으로 줄인다 — 클라이언트가 "많이"를 원한 것이지 잘못된 요청을 보낸 게 아니다.
     */
    public static Pageable pageable(int page, int size, Sort sort) {
        if (page < 0 || size < 1) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "page는 0 이상, size는 1 이상이어야 합니다.");
        }
        return PageRequest.of(page, Math.min(size, MAX_SIZE), sort);
    }
}
