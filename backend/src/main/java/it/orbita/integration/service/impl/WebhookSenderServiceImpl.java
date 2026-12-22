package it.orbita.integration.service.impl;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.integration.model.WebhookEvent;
import it.orbita.integration.util.Secrets;
import it.orbita.shared.exception.BusinessRuleException;

/**
 * Consegna un messaggio firmato. La firma {@code t=<secondi>,v1=<hmac>} copre orario e corpo, cosi'
 * chi riceve sa che arriva da Orbita e puo' scartare un messaggio vecchio ripetuto da altri.
 */
@Service
class WebhookSenderServiceImpl {

    static final String SIGNATURE = "X-Orbita-Signature";
    static final String EVENT = "X-Orbita-Event";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final WebhookTargetServiceImpl targets;
    /** I rimandi non si seguono: potrebbero portare a un indirizzo che il controllo ha escluso. */
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    record Message(String url, String secret, WebhookEvent event, String body) {}

    record Outcome(boolean delivered, @Nullable Integer code, String error) {}

    WebhookSenderServiceImpl(WebhookTargetServiceImpl targets) {
        this.targets = targets;
    }

    Outcome send(Message message, Instant now) {
        try {
            HttpRequest request = HttpRequest.newBuilder(targets.require(message.url()))
                    .timeout(TIMEOUT)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "Orbita-Webhook/1")
                    .header(EVENT, message.event().type())
                    .header(SIGNATURE, signature(message.secret(), message.body(), now))
                    .POST(HttpRequest.BodyPublishers.ofString(message.body()))
                    .build();
            int code =
                    http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            boolean ok = code >= 200 && code < 300;
            return new Outcome(ok, code, ok ? "" : "Il server ha risposto " + code);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Outcome(false, null, "Invio interrotto");
        } catch (HttpTimeoutException e) {
            return new Outcome(false, null, "Il server non ha risposto in tempo");
        } catch (IOException e) {
            return new Outcome(false, null, "Server non raggiungibile");
        } catch (BusinessRuleException e) {
            return new Outcome(false, null, String.valueOf(e.getMessage()));
        }
    }

    static String signature(String secret, String body, Instant now) {
        long seconds = now.getEpochSecond();
        return "t=" + seconds + ",v1=" + Secrets.hmacSha256(secret, seconds + "." + body);
    }
}
