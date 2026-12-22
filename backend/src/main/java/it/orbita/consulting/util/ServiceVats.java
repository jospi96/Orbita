package it.orbita.consulting.util;

import it.orbita.consulting.dto.ServiceVatDto;
import it.orbita.consulting.entity.ServiceVat;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/** Conversione e controllo dell'IVA delle prestazioni. */
public final class ServiceVats {

    private ServiceVats() {}

    /** Con un'aliquota la natura non si usa, senza e' obbligatoria: lo SDI scarterebbe la fattura. */
    public static ServiceVat checked(ServiceVatDto dto) {
        if (dto.rate().signum() > 0) {
            return new ServiceVat(dto.rate(), null, null);
        }
        String nature = Strings.trimToNull(dto.nature());
        if (nature == null) {
            throw new DomainValidationException("Con IVA a zero serve il codice natura, per esempio N2.1");
        }
        return new ServiceVat(dto.rate(), nature, Strings.trimToNull(dto.note()));
    }

    public static ServiceVatDto toDto(ServiceVat vat) {
        return new ServiceVatDto(vat.getRate(), vat.getNature(), vat.getNote());
    }
}
