package it.orbita.payroll.service;

import java.util.List;
import java.util.UUID;

import it.orbita.payroll.dto.AgreementRulesRequest;
import it.orbita.payroll.dto.AgreementRulesResponse;
import it.orbita.payroll.dto.LocalTaxRequest;
import it.orbita.payroll.dto.LocalTaxResponse;
import it.orbita.payroll.dto.PayItemRequest;
import it.orbita.payroll.dto.PayItemResponse;
import it.orbita.payroll.dto.TaxRulesRequest;
import it.orbita.payroll.dto.TaxRulesResponse;

/** Regole con cui si calcolano i cedolini dell'azienda. */
public interface PayrollSetupService {

    /** Regole di legge per data, dalla piu' recente; quelle iniziali del programma se non ce ne sono. */
    List<TaxRulesResponse> taxRules();

    TaxRulesResponse createTaxRules(TaxRulesRequest request);

    TaxRulesResponse updateTaxRules(UUID id, TaxRulesRequest request);

    void deleteTaxRules(UUID id);

    List<AgreementRulesResponse> agreementRules();

    AgreementRulesResponse updateAgreementRules(UUID agreementId, AgreementRulesRequest request);

    /** Voci di paga; la prima volta prepara quelle piu' comuni. */
    List<PayItemResponse> items();

    PayItemResponse createItem(PayItemRequest request);

    PayItemResponse updateItem(UUID id, PayItemRequest request);

    List<LocalTaxResponse> localTaxes();

    LocalTaxResponse createLocalTax(LocalTaxRequest request);

    LocalTaxResponse updateLocalTax(UUID id, LocalTaxRequest request);

    void deleteLocalTax(UUID id);
}
