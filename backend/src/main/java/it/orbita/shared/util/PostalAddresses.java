package it.orbita.shared.util;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Controlli formali su CAP e province. */
public final class PostalAddresses {

    private static final Pattern ITALIAN_CODE = Pattern.compile("\\d{5}");
    /** All'estero cambiano da paese a paese: lettere, cifre, spazi e trattini, con almeno una cifra. */
    private static final Pattern FOREIGN_CODE = Pattern.compile("(?=.*\\d)[A-Za-z0-9][A-Za-z0-9 -]{1,11}");

    private static final Set<String> PROVINCES = Set.of(
            ("AG AL AN AO AP AQ AR AT AV BA BG BI BL BN BO BR BS BT BZ CA CB CE CH CL CN CO CR CS CT CZ EN FC FE FG FI"
                            + " FM FR GE GO GR IM IS KR LC LE LI LO LT LU MB MC ME MI MN MO MS MT NA NO NU OR PA PC PD PE PG PI"
                            + " PN PO PR PT PU PV PZ RA RC RE RG RI RM RN RO SA SI SO SP SR SS SU SV TA TE TN TO TP TR TS TV UD"
                            + " VA VB VC VE VI VR VT VV"
                            // Province sarde istituite di nuovo, con le sigle che si usavano gia'.
                            + " CI OG OT VS")
                    .split(" "));

    private PostalAddresses() {}

    public static boolean isPostalCode(String country, String value) {
        Pattern pattern = "IT".equals(country) ? ITALIAN_CODE : FOREIGN_CODE;
        return pattern.matcher(value.strip()).matches();
    }

    /** Sigla di una provincia italiana, anche minuscola. */
    public static boolean isItalianProvince(String value) {
        return PROVINCES.contains(value.strip().toUpperCase(Locale.ROOT));
    }
}
