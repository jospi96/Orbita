package it.orbita.ecommerce.payment;

/** Firma i webhook di prova come Stripe, anche per i test di altri pacchetti. */
public final class StripePaymentTestSupport {

    private StripePaymentTestSupport() {}

    public static String sign(long timestamp, String body, String secret) throws Exception {
        return StripePaymentTest.sign(timestamp, body, secret);
    }
}
