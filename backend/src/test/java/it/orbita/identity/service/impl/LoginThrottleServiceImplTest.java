package it.orbita.identity.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.security.SecurityProperties;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginThrottleServiceImplTest {

    private final MutableClock clock = new MutableClock();
    private final LoginThrottleServiceImpl throttle = new LoginThrottleServiceImpl(
            new SecurityProperties(null, null, new SecurityProperties.Login(3, 5, Duration.ofMinutes(15)), false),
            clock);

    @Test
    void anEmailIsBlockedAfterTooManyFailuresUntilTheWindowPasses() {
        for (int i = 0; i < 3; i++) {
            throttle.check("a@test.it", "1.1.1.1");
            throttle.failed("a@test.it", "1.1.1.1");
            clock.advance(Duration.ofMinutes(1));
        }
        assertThatThrownBy(() -> throttle.check("a@test.it", "2.2.2.2"))
                .isInstanceOf(OrbitaException.class)
                .hasMessageContaining("riprova tra 12 minuti");
        assertThatCode(() -> throttle.check("b@test.it", "2.2.2.2")).doesNotThrowAnyException();

        clock.advance(Duration.ofMinutes(12));
        assertThatCode(() -> throttle.check("a@test.it", "1.1.1.1")).doesNotThrowAnyException();
    }

    @Test
    void anIpIsBlockedAcrossEmailsAndASuccessOnlyClearsTheEmail() {
        for (int i = 0; i < 5; i++) {
            throttle.failed("user" + i + "@test.it", "9.9.9.9");
        }
        assertThatThrownBy(() -> throttle.check("altro@test.it", "9.9.9.9")).isInstanceOf(OrbitaException.class);

        throttle.failed("c@test.it", "3.3.3.3");
        throttle.failed("c@test.it", "3.3.3.3");
        throttle.succeeded("c@test.it");
        throttle.failed("c@test.it", "3.3.3.3");
        assertThatCode(() -> throttle.check("c@test.it", "4.4.4.4")).doesNotThrowAnyException();
    }

    /** Orologio che il test fa avanzare. */
    private static final class MutableClock extends Clock {

        private Instant now = Instant.parse("2026-12-20T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
