package com.giapha.modules.community.dto;

/** Phản hồi cấp vé kết nối SSE ngắn hạn (FR-73, NFR-23). */
public record StreamTicketResponse(String ticket, int expiresIn) {
}
