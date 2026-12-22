package it.orbita.billing.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.billing.service.SdiExchangeService;

/** Ogni due minuti invia le fatture in attesa e legge gli esiti dello SDI. */
@Component
class SdiExchangeJob {

    private static final Logger LOG = LoggerFactory.getLogger(SdiExchangeJob.class);

    private final SdiExchangeService sdi;

    SdiExchangeJob(SdiExchangeService sdi) {
        this.sdi = sdi;
    }

    @Scheduled(cron = "${orbita.billing.sdi.cron:30 */2 * * * *}")
    void exchange() {
        int sent = sdi.sendDue();
        int answered = sdi.refreshDue();
        if (sent + answered > 0) {
            LOG.info("SDI: {} documenti inviati, {} esiti ricevuti", sent, answered);
        }
    }
}
