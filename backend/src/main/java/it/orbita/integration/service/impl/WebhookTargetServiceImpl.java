package it.orbita.integration.service.impl;

import java.math.BigInteger;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import it.orbita.integration.exception.IntegrationErrorCode;
import it.orbita.shared.exception.BusinessRuleException;

/**
 * Controlla gli indirizzi dei webhook: solo HTTPS e solo verso Internet. Senza questo controllo
 * un'azienda potrebbe usare Orbita per chiamare i servizi interni della rete in cui gira.
 */
@Service
class WebhookTargetServiceImpl {

    /** Reti locali, riservate o che possono nascondere un indirizzo IPv4 locale (RFC 6890). */
    private static final List<Range> RESERVED = Stream.of(
                    "0.0.0.0/8",
                    "10.0.0.0/8",
                    "100.64.0.0/10",
                    "127.0.0.0/8",
                    "169.254.0.0/16",
                    "172.16.0.0/12",
                    "192.0.0.0/24",
                    "192.168.0.0/16",
                    "198.18.0.0/15",
                    "224.0.0.0/3",
                    "::/96",
                    "64:ff9b::/32",
                    "2002::/16",
                    "fc00::/7",
                    "fe80::/9",
                    "ff00::/8")
            .map(Range::of)
            .toList();

    private final boolean allowPrivateHosts;

    WebhookTargetServiceImpl(@Value("${orbita.webhooks.allow-private-hosts:false}") boolean allowPrivateHosts) {
        this.allowPrivateHosts = allowPrivateHosts;
    }

    /** @throws BusinessRuleException se l'indirizzo non si puo' chiamare */
    URI require(String url) {
        URI uri;
        try {
            uri = new URI(url.trim());
        } catch (URISyntaxException e) {
            throw refused("L'indirizzo non e' valido");
        }
        boolean plainAllowed = allowPrivateHosts && "http".equalsIgnoreCase(uri.getScheme());
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !plainAllowed) {
            throw refused("L'indirizzo deve iniziare con https://");
        }
        if (uri.getHost() == null || uri.getUserInfo() != null) {
            throw refused("L'indirizzo non e' valido");
        }
        if (!allowPrivateHosts) {
            requirePublic(uri.getHost());
        }
        return uri;
    }

    private static void requirePublic(String host) {
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw refused("Non trovo il server " + host);
        }
        if (Arrays.stream(addresses).anyMatch(address -> !isPublic(address))) {
            throw refused("L'indirizzo porta a una rete privata");
        }
    }

    static boolean isPublic(InetAddress address) {
        return RESERVED.stream().noneMatch(range -> range.contains(address.getAddress()));
    }

    /** Un blocco di indirizzi, es. {@code 10.0.0.0/8}. */
    private record Range(byte[] start, int bits) {

        static Range of(String cidr) {
            String[] parts = cidr.split("/");
            return new Range(literal(parts[0]), Integer.parseInt(parts[1]));
        }

        /** Un indirizzo gia' numerico: qui non parte nessuna ricerca DNS. */
        private static byte[] literal(String address) {
            try {
                return InetAddress.getByName(address).getAddress();
            } catch (UnknownHostException e) {
                throw new IllegalStateException(e);
            }
        }

        boolean contains(byte[] address) {
            if (address.length != start.length) {
                return false;
            }
            int shift = start.length * Byte.SIZE - bits;
            return new BigInteger(1, address).shiftRight(shift).equals(new BigInteger(1, start).shiftRight(shift));
        }
    }

    private static BusinessRuleException refused(String reason) {
        return new BusinessRuleException(IntegrationErrorCode.INVALID_WEBHOOK_URL, reason);
    }
}
