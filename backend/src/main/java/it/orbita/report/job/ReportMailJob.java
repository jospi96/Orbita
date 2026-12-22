package it.orbita.report.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.report.service.ReportScheduleService;

/** Dalle 7 di mattina manda i report del giorno; i giri dopo recuperano quelli non riusciti. */
@Component
class ReportMailJob {

    private static final Logger LOG = LoggerFactory.getLogger(ReportMailJob.class);

    private final ReportScheduleService schedules;

    ReportMailJob(ReportScheduleService schedules) {
        this.schedules = schedules;
    }

    @Scheduled(cron = "${orbita.reports.cron:0 5 7-23 * * *}", zone = "Europe/Rome")
    void send() {
        int sent = schedules.sendDue();
        if (sent > 0) {
            LOG.info("Report periodici messi in coda: {}", sent);
        }
    }
}
