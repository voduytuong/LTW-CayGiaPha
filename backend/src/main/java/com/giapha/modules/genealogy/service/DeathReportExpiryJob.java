package com.giapha.modules.genealogy.service;

import com.giapha.modules.genealogy.repository.DeathReportRepository;
import java.time.Clock;
import java.time.Duration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DeathReportExpiryJob {
    private static final int BATCH_SIZE = 100;

    private final DeathReportRepository reports;
    private final DeathReportService service;
    private final Clock clock;

    public DeathReportExpiryJob(DeathReportRepository reports, DeathReportService service, Clock clock) {
        this.reports = reports;
        this.service = service;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${genealogy.death-report-expiry-delay-ms:60000}")
    public void expireDueReports() {
        var cutoff = clock.instant().minus(Duration.ofDays(7));
        reports.findDueIds(cutoff, BATCH_SIZE).forEach(service::expire);
    }
}