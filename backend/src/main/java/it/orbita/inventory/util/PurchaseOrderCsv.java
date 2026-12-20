package it.orbita.inventory.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.dto.PurchaseOrderLineResponse;
import it.orbita.inventory.dto.PurchaseOrderResponse;
import it.orbita.inventory.entity.OrderFormatColumn;
import it.orbita.product.dto.VariantSummary;

/** Scrive il CSV di un ordine con le colonne, il separatore e i decimali scelti per il fornitore. */
public record PurchaseOrderCsv(
        String separator, boolean decimalComma, boolean header, List<OrderFormatColumn> columns) {

    private static final String BOM = "\uFEFF";
    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");

    public String write(PurchaseOrderResponse order, Map<UUID, VariantSummary> variants) {
        StringBuilder out = new StringBuilder(BOM);
        if (header) {
            out.append(String.join(
                            separator,
                            columns.stream().map(c -> cell(c.getHeader())).toList()))
                    .append("\r\n");
        }
        for (PurchaseOrderLineResponse line : order.lines()) {
            VariantSummary v = variants.get(line.variantId());
            out.append(String.join(
                            separator,
                            columns.stream()
                                    .map(c -> cell(value(c, order, line, v)))
                                    .toList()))
                    .append("\r\n");
        }
        return out.toString();
    }

    private @Nullable String value(
            OrderFormatColumn column,
            PurchaseOrderResponse order,
            PurchaseOrderLineResponse line,
            @Nullable VariantSummary variant) {
        return switch (column.getField()) {
            case ORDER_NUMBER -> order.number();
            case ORDER_DATE -> LocalDate.ofInstant(order.createdAt(), ZONE).toString();
            case EXPECTED_ON ->
                order.expectedOn() == null ? null : order.expectedOn().toString();
            case WAREHOUSE -> order.warehouseName();
            case NOTE -> order.note();
            default -> lineValue(column, line, variant);
        };
    }

    private @Nullable String lineValue(
            OrderFormatColumn column, PurchaseOrderLineResponse line, @Nullable VariantSummary variant) {
        return switch (column.getField()) {
            case SUPPLIER_CODE -> line.supplierCode();
            case VARIANT_CODE -> line.variantCode();
            case BARCODE -> variant == null ? null : variant.barcode();
            case DESCRIPTION -> line.label().isEmpty() ? line.title() : line.title() + " " + line.label();
            case QUANTITY -> Integer.toString(line.quantity());
            case UNIT_COST -> amount(line.unitCost());
            case LINE_TOTAL ->
                line.unitCost() == null ? null : amount(line.unitCost().multiply(BigDecimal.valueOf(line.quantity())));
            default -> null;
        };
    }

    private @Nullable String amount(@Nullable BigDecimal value) {
        if (value == null) {
            return null;
        }
        String plain = value.setScale(2, RoundingMode.HALF_UP).toPlainString();
        return decimalComma ? plain.replace('.', ',') : plain;
    }

    private String cell(@Nullable String value) {
        if (value == null) {
            return "";
        }
        boolean quote =
                value.contains(separator) || value.contains("\"") || value.contains("\n") || value.contains("\r");
        return quote ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }
}
