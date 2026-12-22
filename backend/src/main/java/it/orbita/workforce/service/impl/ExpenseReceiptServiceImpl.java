package it.orbita.workforce.service.impl;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.workforce.dao.ExpenseReceiptRepository;
import it.orbita.workforce.dto.ExpenseFile;
import it.orbita.workforce.entity.ExpenseItem;
import it.orbita.workforce.entity.ExpenseReceipt;
import it.orbita.workforce.entity.ExpenseReport;
import it.orbita.workforce.exception.WorkforceErrorCode;

/** File delle ricevute, nel database: seguono i backup e non si perdono a un riavvio. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class ExpenseReceiptServiceImpl {

    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_NAME = 150;

    /** Primi byte dei formati ammessi: l'estensione non basta. */
    private static final Map<String, byte[]> FORMATS = Map.of(
            "application/pdf",
            "%PDF".getBytes(StandardCharsets.US_ASCII),
            "image/jpeg",
            new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF},
            "image/png",
            new byte[] {(byte) 0x89, 'P', 'N', 'G'});

    private final ExpenseReceiptRepository receipts;

    ExpenseReceiptServiceImpl(ExpenseReceiptRepository receipts) {
        this.receipts = receipts;
    }

    void save(UUID itemId, ExpenseFile file) {
        if (file.content().length > MAX_BYTES) {
            throw invalid("La ricevuta supera i 5 MB");
        }
        String type = FORMATS.entrySet().stream()
                .filter(format -> startsWith(file.content(), format.getValue()))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow(() -> invalid("La ricevuta deve essere un PDF, un JPEG o un PNG"));
        String name = file.name().replaceAll("[\\p{Cntrl}\"\\\\/]", "_");
        ExpenseReceipt receipt = receipts.findByItemId(itemId).orElseGet(() -> new ExpenseReceipt(itemId));
        receipt.replace(
                name.length() > MAX_NAME ? name.substring(name.length() - MAX_NAME) : name, type, file.content());
        receipts.saveAndFlush(receipt);
    }

    ExpenseFile get(UUID itemId) {
        return receipts.findByItemId(itemId)
                .map(receipt -> new ExpenseFile(receipt.getName(), receipt.getMediaType(), receipt.getContent()))
                .orElseThrow(() -> new ResourceNotFoundException("Ricevuta", itemId));
    }

    /** Nome del file per spesa. */
    Map<UUID, String> names(List<ExpenseReport> reports) {
        List<UUID> items = reports.stream()
                .flatMap(report -> report.getItems().stream())
                .map(ExpenseItem::getId)
                .toList();
        return items.isEmpty()
                ? Map.of()
                : receipts.names(items).stream()
                        .collect(Collectors.toMap(
                                ExpenseReceiptRepository.ReceiptName::getItemId,
                                ExpenseReceiptRepository.ReceiptName::getName));
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        return bytes.length >= prefix.length && Arrays.equals(bytes, 0, prefix.length, prefix, 0, prefix.length);
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(WorkforceErrorCode.INVALID_EXPENSE, message);
    }
}
