package it.orbita.billing.service.impl;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.billing.dao.BillingDocumentRepository;
import it.orbita.billing.dao.ReceiptEntryRepository;
import it.orbita.billing.dto.BillingFile;
import it.orbita.billing.dto.ReceiptDayResponse;
import it.orbita.billing.dto.ReceiptRegisterResponse;
import it.orbita.billing.dto.VatSummaryResponse;
import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.ReceiptEntry;
import it.orbita.billing.entity.VatSummary;
import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.billing.service.BillingExportService;
import it.orbita.billing.util.BillingCsv;
import it.orbita.shared.exception.BusinessRuleException;

@Service
@Transactional(readOnly = true)
class BillingExportServiceImpl implements BillingExportService {

    private static final int MAX_DAYS = 366;
    private static final String CSV = "text/csv;charset=UTF-8";

    private final ReceiptEntryRepository receipts;
    private final BillingDocumentRepository documents;

    BillingExportServiceImpl(ReceiptEntryRepository receipts, BillingDocumentRepository documents) {
        this.receipts = receipts;
        this.documents = documents;
    }

    @Override
    public ReceiptRegisterResponse receipts(LocalDate from, LocalDate to) {
        requirePeriod(from, to);
        List<ReceiptEntry> entries = receipts.findByDateBetweenOrderByDateAscCreatedAtAsc(from, to);
        List<ReceiptDayResponse> days = entries.stream()
                .collect(Collectors.groupingBy(ReceiptEntry::getDate, TreeMap::new, Collectors.toList()))
                .entrySet()
                .stream()
                .map(day -> new ReceiptDayResponse(
                        day.getKey(), day.getValue().size(), total(day.getValue()), vatTotals(day.getValue())))
                .toList();
        return new ReceiptRegisterResponse(from, to, total(entries), vatTotals(entries), days);
    }

    @Override
    public BillingFile receiptsCsv(LocalDate from, LocalDate to) {
        return csv("corrispettivi", from, to, BillingCsv.receipts(receipts(from, to)));
    }

    @Override
    public BillingFile documentsCsv(LocalDate from, LocalDate to) {
        requirePeriod(from, to);
        return csv("fatture", from, to, BillingCsv.documents(issued(from, to)));
    }

    @Override
    public BillingFile xmlArchive(LocalDate from, LocalDate to) {
        requirePeriod(from, to);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (BillingDocument document : issued(from, to)) {
                zip.putNextEntry(new ZipEntry(document.getFileName()));
                zip.write(document.getXml().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Archivio delle fatture non generato", e);
        }
        return new BillingFile("fatture-xml-" + from + "-" + to + ".zip", "application/zip", bytes.toByteArray());
    }

    private List<BillingDocument> issued(LocalDate from, LocalDate to) {
        return documents.findByIssueDateBetweenOrderByIssueDateAscCreatedAtAsc(from, to);
    }

    private static BillingFile csv(String name, LocalDate from, LocalDate to, String content) {
        return new BillingFile(name + "-" + from + "-" + to + ".csv", CSV, content.getBytes(StandardCharsets.UTF_8));
    }

    private static void requirePeriod(LocalDate from, LocalDate to) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            throw new BusinessRuleException(BillingErrorCode.INVALID_PERIOD, "Scegli un periodo di al massimo un anno");
        }
    }

    private static BigDecimal total(List<ReceiptEntry> entries) {
        return entries.stream().map(ReceiptEntry::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Totali per aliquota, natura e tipo di IVA. */
    private static List<VatSummaryResponse> vatTotals(List<ReceiptEntry> entries) {
        Map<String, VatSummaryResponse> totals = new TreeMap<>();
        entries.stream()
                .flatMap(entry -> entry.getVatSummary().stream())
                .map(BillingExportServiceImpl::toResponse)
                .forEach(vat -> totals.merge(
                        "%06.2f|%s|%s".formatted(vat.rate(), vat.nature(), vat.foreignVat()),
                        vat,
                        (a, b) -> new VatSummaryResponse(
                                a.rate(),
                                a.foreignVat(),
                                a.nature(),
                                a.note(),
                                a.taxable().add(b.taxable()),
                                a.vat().add(b.vat()))));
        return List.copyOf(totals.values());
    }

    static VatSummaryResponse toResponse(VatSummary vat) {
        return new VatSummaryResponse(
                vat.getRate(), vat.isForeignVat(), vat.getNature(), vat.getNote(), vat.getTaxable(), vat.getVat());
    }
}
