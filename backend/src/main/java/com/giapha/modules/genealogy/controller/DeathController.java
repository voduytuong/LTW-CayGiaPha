package com.giapha.modules.genealogy.controller;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.web.ApiResponse;
import com.giapha.modules.genealogy.dto.DeathReportRequest;
import com.giapha.modules.genealogy.dto.DeathReportResponse;
import com.giapha.modules.genealogy.dto.MarkDeathRequest;
import com.giapha.modules.genealogy.dto.PersonResponse;
import com.giapha.modules.genealogy.service.DeathReportService;
import com.giapha.modules.genealogy.service.DeathService;
import com.giapha.modules.genealogy.service.PersonService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/persons/{id}")
public class DeathController {
    private final DeathService deaths;
    private final DeathReportService reports;
    private final PersonService people;

    public DeathController(DeathService deaths, DeathReportService reports, PersonService people) {
        this.deaths = deaths;
        this.reports = reports;
        this.people = people;
    }

    @PutMapping("/death")
    public ApiResponse<PersonResponse> markDeath(@PathVariable UUID id,
            @Valid @RequestBody MarkDeathRequest request) {
        deaths.mark(id, request);
        return ApiResponse.ok(people.read(id));
    }

    @PostMapping("/death-reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<DeathReportResponse> submitReport(@PathVariable UUID id,
            @Valid @RequestBody DeathReportRequest request) {
        return ApiResponse.ok(reports.submit(id, request));
    }

    @PatchMapping("/death-reports/{reportId}")
    public ApiResponse<DeathReportResponse> confirmReport(@PathVariable UUID id, @PathVariable UUID reportId) {
        var result = reports.confirm(id, reportId);
        if (result.expired()) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Báo đã hết hạn.");
        }
        return ApiResponse.ok(result.report());
    }
}