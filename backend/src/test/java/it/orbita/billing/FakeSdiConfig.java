package it.orbita.billing;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import it.orbita.billing.spi.EInvoiceException;
import it.orbita.billing.spi.EInvoiceFile;
import it.orbita.billing.spi.EInvoiceProvider;
import it.orbita.billing.spi.SdiOutcome;

/** Intermediario finto: registra i file ricevuti e risponde come gli dice il test. */
@TestConfiguration(proxyBeanMethods = false)
class FakeSdiConfig {

    @Bean
    FakeSdi fakeSdi() {
        return new FakeSdi();
    }

    static class FakeSdi implements EInvoiceProvider {

        final Map<String, String> files = new ConcurrentHashMap<>();
        final Map<String, SdiOutcome> outcomes = new ConcurrentHashMap<>();
        volatile EInvoiceException failure;

        @Override
        public String code() {
            return "EINVOICE_FAKE";
        }

        @Override
        public String displayName() {
            return "SDI finto";
        }

        @Override
        public String description() {
            return "Solo per i test";
        }

        @Override
        public String transmitterId() {
            return "09999999990";
        }

        @Override
        public String send(EInvoiceFile file, Map<String, String> configuration) {
            if (failure != null) {
                throw failure;
            }
            files.put(file.fileName(), file.xml());
            return file.fileName();
        }

        @Override
        public Optional<SdiOutcome> outcome(String reference, Map<String, String> configuration) {
            return Optional.ofNullable(outcomes.get(reference));
        }
    }
}
