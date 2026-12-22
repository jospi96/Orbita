package it.orbita.billing.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;

import it.orbita.billing.entity.BillingSettings;
import it.orbita.billing.entity.DocumentLine;
import it.orbita.billing.entity.VatSummary;
import it.orbita.ecommerce.dto.OrderBillingData;
import it.orbita.ecommerce.dto.OrderLineResponse;
import it.orbita.ecommerce.dto.OrderVatDto;
import it.orbita.ecommerce.model.VatTreatment;

/** Conti dei documenti: dagli importi dell'ordine (IVA compresa, nella sua valuta) a imponibile e imposta in euro. */
@Service
class DocumentAmountServiceImpl {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int CENTS = 2;
    private static final int UNIT_SCALE = 8;
    /** Sotto questa soglia la differenza tra righe e riepilogo e' solo arrotondamento. */
    private static final BigDecimal ROUNDING = new BigDecimal("0.05");

    private static final BigDecimal HALF_CENT = new BigDecimal("0.005");
    private static final BigDecimal STAMP_THRESHOLD = new BigDecimal("77.47");
    private static final BigDecimal STAMP = new BigDecimal("2.00");
    /** Nature soggette a bollo; esportazioni e cessioni intracomunitarie ne sono esenti. */
    private static final Set<String> STAMP_NATURES = Set.of("N1", "N2.1", "N2.2", "N3.5", "N3.6", "N4");

    private static final String OSS_NATURE = "N3.2";
    private static final String OSS_NOTE = "IVA assolta nel paese UE di destinazione (regime OSS)";

    /** Riepilogo IVA in euro la cui somma, imposta compresa, e' esattamente {@code grossEur}. */
    List<VatSummary> summarize(List<OrderVatDto> shares, BigDecimal grossEur, BillingSettings settings) {
        BigDecimal gross = shares.stream().map(OrderVatDto::gross).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<BigDecimal> converted = new ArrayList<>();
        int largest = 0;
        for (OrderVatDto share : shares) {
            converted.add(share.gross().multiply(grossEur).divide(gross, CENTS, RoundingMode.HALF_UP));
            if (converted.getLast().compareTo(converted.get(largest)) > 0) {
                largest = converted.size() - 1;
            }
        }
        BigDecimal difference = grossEur.subtract(converted.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        converted.set(largest, converted.get(largest).add(difference));

        List<VatSummary> summary = new ArrayList<>();
        for (int i = 0; i < shares.size(); i++) {
            summary.add(summary(shares.get(i), converted.get(i), settings));
        }
        return summary;
    }

    private static VatSummary summary(OrderVatDto share, BigDecimal gross, BillingSettings settings) {
        BigDecimal taxable = net(gross, share.rate(), CENTS);
        BigDecimal vat = gross.subtract(taxable);
        boolean foreign =
                share.treatment() == VatTreatment.DESTINATION && share.rate().signum() > 0;
        if (foreign) {
            return new VatSummary(
                    share.rate(),
                    true,
                    Objects.requireNonNullElse(share.nature(), OSS_NATURE),
                    Objects.requireNonNullElse(share.note(), OSS_NOTE),
                    taxable,
                    vat);
        }
        if (share.rate().signum() > 0) {
            return new VatSummary(share.rate(), false, null, null, taxable, vat);
        }
        boolean exemptSale = share.treatment() == VatTreatment.EXEMPT && share.nature() != null;
        return new VatSummary(
                share.rate(),
                false,
                exemptSale ? share.nature() : settings.getZeroRateNature(),
                exemptSale ? share.note() : settings.getZeroRateNote(),
                taxable,
                vat);
    }

    /** Righe della fattura: articoli a prezzo pieno, spedizione e supplementi, sconto per aliquota. */
    List<DocumentLine> invoiceLines(OrderBillingData order, BigDecimal grossEur, List<VatSummary> summary) {
        BigDecimal exchange = grossEur.divide(order.total(), 12, RoundingMode.HALF_UP);
        List<DocumentLine> lines = new ArrayList<>();
        for (OrderLineResponse item : order.lines()) {
            String description = item.label() == null ? item.title() : item.title() + " - " + item.label();
            lines.add(new DocumentLine(
                    item.variantCode().isBlank() ? null : limit(item.variantCode(), 35),
                    description,
                    item.quantity(),
                    net(item.unitPrice().multiply(exchange), item.vatRate(), UNIT_SCALE),
                    item.vatRate()));
        }
        if (order.accessories().signum() > 0) {
            BigDecimal top = summary.stream()
                    .map(VatSummary::getRate)
                    .max(Comparator.naturalOrder())
                    .orElseThrow();
            lines.add(new DocumentLine(
                    null,
                    "Spedizione e supplementi",
                    1,
                    net(order.accessories().multiply(exchange), top, UNIT_SCALE),
                    top));
        }
        for (VatSummary vat : summary) {
            BigDecimal listed = lines.stream()
                    .filter(line -> line.getRate().compareTo(vat.getRate()) == 0)
                    .map(DocumentLine::getTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal difference = vat.getTaxable().subtract(listed);
            if (difference.abs().compareTo(HALF_CENT) > 0) {
                boolean rounding = difference.abs().compareTo(ROUNDING) < 0;
                lines.add(new DocumentLine(null, rounding ? "Arrotondamento" : "Sconto", 1, difference, vat.getRate()));
            }
        }
        return lines;
    }

    List<DocumentLine> refundLines(String orderNumber, List<VatSummary> summary) {
        return summary.stream()
                .map(vat ->
                        new DocumentLine(null, "Rimborso ordine " + orderNumber, 1, vat.getTaxable(), vat.getRate()))
                .toList();
    }

    BigDecimal stampDuty(List<VatSummary> summary, BillingSettings settings) {
        BigDecimal subject = summary.stream()
                .filter(vat -> vat.getNature() != null && STAMP_NATURES.contains(vat.getNature()))
                .map(VatSummary::getTaxable)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return settings.isStampDuty() && subject.compareTo(STAMP_THRESHOLD) > 0 ? STAMP : BigDecimal.ZERO;
    }

    /** Importo di un ordine in euro, al cambio applicato al cliente. */
    static BigDecimal toEuro(OrderBillingData order, BigDecimal amount) {
        if (order.currency().equals("EUR")) {
            return amount;
        }
        return amount.multiply(order.totalEur()).divide(order.total(), CENTS, RoundingMode.HALF_UP);
    }

    private static BigDecimal net(BigDecimal gross, BigDecimal rate, int scale) {
        return gross.multiply(HUNDRED).divide(HUNDRED.add(rate), scale, RoundingMode.HALF_UP);
    }

    private static String limit(String value, int max) {
        return value.length() > max ? value.substring(0, max) : value;
    }
}
