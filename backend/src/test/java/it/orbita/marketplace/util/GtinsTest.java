package it.orbita.marketplace.util;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class GtinsTest {

    @ParameterizedTest
    @CsvSource({
        "4006381333931,true",
        "036000291452,true",
        "96385074,true",
        "4006381333932,false",
        "20000001,false",
        "ABC,false",
        ",false"
    })
    void checksLengthAndControlDigit(String code, boolean valid) {
        assertThat(Gtins.isValid(code)).isEqualTo(valid);
    }
}
