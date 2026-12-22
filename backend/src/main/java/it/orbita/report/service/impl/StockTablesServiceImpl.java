package it.orbita.report.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dto.LotResponse;
import it.orbita.inventory.dto.StockValueRow;
import it.orbita.inventory.service.StockReportService;
import it.orbita.inventory.service.StockService;
import it.orbita.report.dto.DashboardResponse;
import it.orbita.report.model.ReportType;
import it.orbita.report.util.ReportPeriod;
import it.orbita.report.util.SalesTotals;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableBuilder;

/** Tabelle sulla situazione di oggi del magazzino. */
@Service
@Transactional(readOnly = true)
class StockTablesServiceImpl {

    static final int STALE_DAYS = 90;
    static final int EXPIRY_DAYS = 30;
    private static final int MAX_DAYS = 3650;

    private final StockReportService stock;
    private final StockService lots;
    private final Clock clock;

    StockTablesServiceImpl(StockReportService stock, StockService lots, Clock clock) {
        this.stock = stock;
        this.lots = lots;
        this.clock = clock;
    }

    DataTable table(ReportType type, @Nullable Integer days) {
        return switch (type) {
            case STOCK_VALUE -> value();
            case STALE_PRODUCTS -> stale(limit(days, STALE_DAYS));
            case LOW_STOCK -> lowStock();
            case EXPIRING_LOTS -> expiring(limit(days, EXPIRY_DAYS));
            default -> throw new IllegalArgumentException("Non è un report di magazzino: " + type);
        };
    }

    private static int limit(@Nullable Integer days, int usual) {
        return days == null ? usual : Math.clamp(days, 1, MAX_DAYS);
    }

    DashboardResponse.StockTotals summary() {
        List<StockValueRow> rows = stock.stock();
        List<StockValueRow> still =
                rows.stream().filter(row -> isStale(row, STALE_DAYS)).toList();
        return new DashboardResponse.StockTotals(
                valueOf(rows),
                (int) rows.stream().filter(StockValueRow::lowStock).count(),
                still.size(),
                valueOf(still),
                lots.lots(null, EXPIRY_DAYS).size());
    }

    private String today() {
        return "Situazione al " + ReportPeriod.format(ReportPeriod.today(clock));
    }

    private DataTable value() {
        List<StockValueRow> rows =
                stock.stock().stream().filter(row -> row.onHand() > 0).toList();
        TableBuilder table = new TableBuilder(ReportType.STOCK_VALUE.title(), today())
                .text("Codice")
                .text("Articolo")
                .integer("Giacenza")
                .money("Costo medio")
                .money("Valore");
        rows.stream()
                .sorted(Comparator.comparing(
                        StockTablesServiceImpl::value, Comparator.nullsLast(Comparator.reverseOrder())))
                .forEach(row -> table.row(row.code(), name(row), row.onHand(), averageCost(row), value(row)));
        table.totals("Totale", "", pieces(rows), null, valueOf(rows));
        long unknown = rows.stream().filter(row -> row.averageCost() == null).count();
        if (unknown > 0) {
            table.note("Articoli senza un costo noto, fuori dal totale: " + unknown + ".");
        }
        return table.build();
    }

    private DataTable stale(int days) {
        List<StockValueRow> rows =
                stock.stock().stream().filter(row -> isStale(row, days)).toList();
        TableBuilder table = new TableBuilder(
                        ReportType.STALE_PRODUCTS.title(), today() + ", senza vendite da almeno " + days + " giorni")
                .text("Codice")
                .text("Articolo")
                .integer("Giacenza")
                .date("Ultima vendita")
                .integer("Giorni fermo")
                .money("Valore");
        rows.stream()
                .sorted(Comparator.comparing(this::stillDays).reversed())
                .forEach(row -> table.row(
                        row.code(),
                        name(row),
                        row.onHand(),
                        row.lastSaleAt() == null ? null : ReportPeriod.day(row.lastSaleAt()),
                        stillDays(row),
                        value(row)));
        table.totals("Totale", "", pieces(rows), null, null, valueOf(rows));
        table.note("Per gli articoli mai venduti i giorni si contano dal primo carico.");
        return table.build();
    }

    private DataTable lowStock() {
        TableBuilder table = new TableBuilder(ReportType.LOW_STOCK.title(), today())
                .text("Codice")
                .text("Articolo")
                .integer("Disponibili")
                .integer("Soglia di riordino")
                .integer("Giacenza");
        stock.stock().stream()
                .filter(StockValueRow::lowStock)
                .forEach(
                        row -> table.row(row.code(), name(row), row.available(), row.reorderThreshold(), row.onHand()));
        table.note("Disponibili: pezzi vendibili online, senza quelli prenotati dagli ordini in attesa.");
        return table.build();
    }

    private DataTable expiring(int days) {
        TableBuilder table = new TableBuilder(ReportType.EXPIRING_LOTS.title(), today() + ", entro " + days + " giorni")
                .text("Codice")
                .text("Articolo")
                .text("Lotto")
                .text("Magazzino")
                .date("Scadenza")
                .integer("Giorni alla scadenza")
                .integer("Pezzi");
        LocalDate today = ReportPeriod.today(clock);
        for (LotResponse lot : lots.lots(null, days)) {
            table.row(
                    lot.variantCode(),
                    lot.title(),
                    lot.lotCode(),
                    lot.warehouseName(),
                    lot.expiresOn(),
                    lot.expiresOn() == null ? null : ChronoUnit.DAYS.between(today, lot.expiresOn()),
                    lot.quantity());
        }
        table.note("I giorni negativi sono lotti già scaduti.");
        return table.build();
    }

    private boolean isStale(StockValueRow row, int days) {
        return row.onHand() > 0 && stillDays(row) >= days;
    }

    /** Giorni dall'ultima vendita o, se non c'e', dal primo carico. */
    private long stillDays(StockValueRow row) {
        Instant since = row.lastSaleAt() == null ? row.firstMovementAt() : row.lastSaleAt();
        return since == null ? 0 : ChronoUnit.DAYS.between(ReportPeriod.day(since), ReportPeriod.today(clock));
    }

    private static String name(StockValueRow row) {
        return row.label().isBlank() ? row.title() : row.title() + " - " + row.label();
    }

    private static @Nullable BigDecimal averageCost(StockValueRow row) {
        return row.averageCost() == null ? null : SalesTotals.money(row.averageCost());
    }

    private static @Nullable BigDecimal value(StockValueRow row) {
        return row.averageCost() == null
                ? null
                : SalesTotals.money(row.averageCost().multiply(BigDecimal.valueOf(row.onHand())));
    }

    private static int pieces(List<StockValueRow> rows) {
        return rows.stream().mapToInt(StockValueRow::onHand).sum();
    }

    private static BigDecimal valueOf(List<StockValueRow> rows) {
        return rows.stream()
                .filter(row -> row.onHand() > 0)
                .map(StockTablesServiceImpl::value)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
