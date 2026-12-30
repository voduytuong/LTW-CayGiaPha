package com.giapha.modules.events.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.events.dto.EventRequest;
import com.giapha.modules.events.dto.EventResponse;
import com.giapha.modules.events.entity.EventType;
import com.giapha.modules.events.service.EventService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public PageResponse<EventResponse> list(
            @RequestParam(name = "type", required = false) EventType type,
            @RequestParam(name = "familyId", required = false) UUID familyId,
            @RequestParam(name = "page", defaultValue = "0")
            @Min(value = 0, message = "Số trang phải lớn hơn hoặc bằng 0")
            @Max(value = 1_000_000, message = "Số trang quá lớn") int page,
            @RequestParam(name = "size", defaultValue = "20")
            @Min(value = 1, message = "Kích thước trang tối thiểu là 1")
            @Max(value = 100, message = "Kích thước trang tối đa là 100") int size,
            @RequestParam(name = "sort", required = false) String sort) {
        return eventService.list(type, familyId, page, size, sort);
    }

    @GetMapping("/{id}")
    public ApiResponse<EventResponse> get(@PathVariable("id") UUID id) {
        return ApiResponse.ok(eventService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<EventResponse> create(@Valid @RequestBody EventRequest request,
                                             @RequestParam(name = "familyId", required = false) UUID familyId) {
        return ApiResponse.ok(eventService.create(request, familyId));
    }

    @PutMapping("/{id}")
    public ApiResponse<EventResponse> update(@PathVariable("id") UUID id,
                                             @Valid @RequestBody EventRequest request) {
        return ApiResponse.ok(eventService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") UUID id) {
        eventService.delete(id);
        return ApiResponse.ok(null);
    }
}
