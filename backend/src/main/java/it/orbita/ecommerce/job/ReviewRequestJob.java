package it.orbita.ecommerce.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.service.ReviewService;

/** Ogni ora invita a recensire i clienti degli ordini consegnati, se l'azienda lo ha chiesto. */
@Component
class ReviewRequestJob {

    private static final Logger LOG = LoggerFactory.getLogger(ReviewRequestJob.class);

    private final ReviewService reviews;

    ReviewRequestJob(ReviewService reviews) {
        this.reviews = reviews;
    }

    @Scheduled(cron = "${orbita.shop.review-request-cron:0 20 9-19 * * *}", zone = "Europe/Rome")
    void run() {
        int sent = reviews.requestDue();
        if (sent > 0) {
            LOG.info("Inviti a recensire messi in coda: {}", sent);
        }
    }
}
