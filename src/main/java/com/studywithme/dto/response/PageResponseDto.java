package com.studywithme.dto.response;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * DTO phân trang ổn định (giữ nguyên cấu trúc JSON content/totalElements/totalPages/number/size/first/last)
 * thay cho việc serialize trực tiếp PageImpl của Spring Data.
 */
public record PageResponseDto<T>(
        List<T> content,
        long totalElements,
        int totalPages,
        int number,
        int size,
        boolean first,
        boolean last,
        int numberOfElements,
        boolean empty
) {
    public static <T> PageResponseDto<T> from(Page<T> page) {
        return new PageResponseDto<>(
                page.getContent(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.getNumber(),
                page.getSize(),
                page.isFirst(),
                page.isLast(),
                page.getNumberOfElements(),
                page.isEmpty()
        );
    }
}
