package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

import it.orbita.payroll.dto.PayEntryResponse;
import it.orbita.payroll.dto.SlipLineResponse;
import it.orbita.payroll.entity.PayEntry;
import it.orbita.payroll.entity.PayItem;
import it.orbita.payroll.model.PayItemKind;
import it.orbita.payroll.model.SlipSection;

/** Righe del cedolino che nascono dalle voci aggiunte a mano. */
public final class SlipLines {

    private SlipLines() {}

    public static SlipCalculator.Line of(PayEntry entry, BigDecimal hourly) {
        PayItem item = entry.getItem();
        String label = entry.getNote() == null ? item.getName() : item.getName() + " (" + entry.getNote() + ")";
        BigDecimal quantity = entry.getQuantity();
        BigDecimal rate = null;
        BigDecimal amount = entry.getAmount();
        if (quantity != null) {
            rate = hourly.multiply(item.getHourlyPercent()).movePointLeft(2).setScale(5, RoundingMode.HALF_UP);
            amount = quantity.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        }
        boolean earning = item.getKind() == PayItemKind.EARNING;
        return new SlipCalculator.Line(
                earning && (item.isContributed() || item.isTaxed()) ? SlipSection.EARNINGS : SlipSection.OTHER,
                label,
                quantity,
                rate,
                earning ? amount : amount.negate(),
                item.isContributed(),
                item.isTaxed(),
                item.isSeverance());
    }

    public static SlipLineResponse toResponse(SlipCalculator.Line line) {
        return new SlipLineResponse(line.section(), line.label(), line.quantity(), line.rate(), line.amount());
    }

    public static PayEntryResponse toResponse(PayEntry entry) {
        return new PayEntryResponse(
                entry.getId(),
                entry.getItem().getId(),
                entry.getItem().getName(),
                entry.getNote(),
                entry.getQuantity(),
                entry.getAmount());
    }
}
