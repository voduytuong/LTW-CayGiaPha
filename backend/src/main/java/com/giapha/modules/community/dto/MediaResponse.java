package com.giapha.modules.community.dto;

import com.giapha.modules.community.entity.Media;
import java.time.Instant;
import java.util.UUID;

/** Thông tin tệp đính kèm trả về theo schema MediaSummary trong docs/openapi/common.yaml. */
public record MediaResponse(
        UUID id,
        String url,
        String mimeType,
        String originalName,
        long fileSize,
        Instant createdAt) {

    public static MediaResponse from(Media media) {
        return new MediaResponse(
                media.getId(),
                media.contentUrl(),
                media.getMimeType(),
                media.getOriginalName(),
                media.getFileSize(),
                media.getCreatedAt());
    }
}
