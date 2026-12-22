package it.orbita.shared.util;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class IbansTest {

    @ParameterizedTest
    @CsvSource({
        "IT60X0542811101000000123456, true",
        "DE89370400440532013000, true",
        "IT60X0542811101000000123457, false",
        "IT60X054281110100000012345, false",
        "it60x0542811101000000123456, false",
        "ciao, false"
    })
    void checksFormAndControlDigits(String iban, boolean valid) {
        assertThat(Ibans.isValid(iban)).isEqualTo(valid);
    }
}
