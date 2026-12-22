package it.orbita.shared.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TaxIdsTest {

    @Test
    void normalizesSpacesAndTheItalianPrefix() {
        assertThat(TaxIds.normalize("it 0123456 7897")).isEqualTo("01234567897");
        assertThat(TaxIds.normalize("de123456789")).isEqualTo("DE123456789");
    }

    @Test
    void checksTheControlDigitOfVatIds() {
        assertThat(TaxIds.isVatId("01234567897")).isTrue();
        assertThat(TaxIds.isVatId("01234567890")).isFalse();
        assertThat(TaxIds.isVatId("123")).isFalse();
    }

    @Test
    void acceptsPeopleAndCompaniesAsTaxCodes() {
        assertThat(TaxIds.isTaxCode("RSSNNA80A41L219X")).isTrue();
        assertThat(TaxIds.isTaxCode("01234567897")).isTrue();
        assertThat(TaxIds.isTaxCode("RSSNNA80A41L21")).isFalse();
    }
}
