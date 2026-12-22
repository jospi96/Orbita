package it.orbita.ecommerce.service;

import java.util.List;

import it.orbita.ecommerce.dto.VatRuleDto;

/** Regole IVA per paese di destinazione. Senza regole ogni vendita ha l'IVA italiana. */
public interface VatRuleService {

    /** Regole dell'azienda, in ordine di paese; quella per tutti gli altri paesi e' l'ultima. */
    List<VatRuleDto> list();

    /** Sostituisce tutte le regole. Gli ordini gia' fatti non cambiano. */
    List<VatRuleDto> replace(List<VatRuleDto> rules);
}
