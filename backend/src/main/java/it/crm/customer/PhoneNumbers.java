package it.crm.customer;

/** Normalizzazione minima dei numeri di telefono (prefisso italiano di default). */
final class PhoneNumbers {

    private PhoneNumbers() {
    }

    static String normalize(String raw) {
        String digits = raw.replaceAll("[^0-9+]", "");
        if (digits.startsWith("00")) {
            digits = "+" + digits.substring(2);
        }
        if (!digits.startsWith("+")) {
            digits = "+39" + digits;
        }
        return digits;
    }
}
