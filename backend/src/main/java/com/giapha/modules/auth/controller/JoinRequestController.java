package com.giapha.modules.auth.controller;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.web.ApiResponse;
import com.giapha.modules.auth.dto.JoinRequestCreateRequest;
import com.giapha.modules.auth.dto.JoinRequestResponse;
import com.giapha.modules.auth.dto.JoinRequestReviewRequest;
import com.giapha.modules.auth.service.JoinRequestService;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.auth.dto.JoinRequestSummaryResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/join-requests")
public class JoinRequestController {

    private final JoinRequestService service;

    public JoinRequestController(JoinRequestService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<JoinRequestSummaryResponse> listJoinRequests(
            @RequestParam(defaultValue = "PENDING") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(status, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<JoinRequestResponse> createJoinRequest(
            @Valid @RequestBody JoinRequestCreateRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PatchMapping("/{id}")
    public ApiResponse<JoinRequestResponse> reviewJoinRequest(
            @PathVariable UUID id, @Valid @RequestBody JoinRequestReviewRequest request) {
        if (request.personId() != null) {
            // Gắn hồ sơ chờ PersonCommand.linkAccount.
            throw new ApiException(ErrorCode.VALID_001, "Chưa gắn được hồ sơ khi duyệt");
        }
        return ApiResponse.ok(switch (request.status()) {
            case "APPROVED" -> service.approve(id);
            case "REJECTED" -> service.reject(id, request.rejectReason());
            case "CANCELLED" -> service.cancel(id);
            default -> throw new ApiException(ErrorCode.VALID_001, "Trạng thái không hợp lệ");
        });
    }
}
