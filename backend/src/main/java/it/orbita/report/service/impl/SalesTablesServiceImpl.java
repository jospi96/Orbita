package it.orbita.report.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.SaleData;
import it.orbita.report.dto.ReportTable;
import it.orbita.report.model.Granularity;
import it.orbita.report.model.ReportType;
import it.orbita.report.service.impl.SalesAnalysisServiceImpl.Analysis;
import it.orbita.report.service.impl.SalesAnalysisServiceImpl.Group;
import it.orbita.report.util.ReportPeriod;
import it.orbita.report.util.SalesTotals;
import it.orbita.report.util.TableBuilder;

/** Tabelle di vendite e margini. */
@Service
@Transactional(readOnly = true)
class SalesTablesServiceImpl {

    private static final String REFUNDS_NOTE =
            "Gli importi sono in euro, al netto di sconti e rimborsi, nel giorno in cui l'ordine è stato pagato.";
    private static final String GOODS_NOTE = "Spedizione e supplementi di pagamento non sono compresi.";

    private final SalesAnalysisServiceImpl analyses;

    SalesTablesServiceImpl(SalesAnalysisServiceImpl analyses) {
        this.analyses = analyses;
    }

    ReportTable table(ReportType type, ReportPeriod period, @Nullable Granularity granularity) {
        Analysis analysis = analyses.analyze(period);
        return switch (type) {
            case SALES_BY_PERIOD -> byPeriod(analysis, granularity);
            case SALES_BY_PRODUCT -> byProduct(analysis);
            case SALES_BY_CATEGORY ->
                goods(
                        type,
                        analysis,
                        "Categoria",
                        analyses.byCategory(analysis),
                        "Un prodotto in più categorie conta in ognuna: la somma può superare il totale.");
            case SALES_BY_BRAND -> goods(type, analysis, "Marchio", analyses.byBrand(analysis), null);
            case SALES_BY_CHANNEL -> orders(type, analysis, "Canale", analyses.byChannel(analysis));
            case SALES_BY_COUNTRY -> orders(type, analysis, "Paese", analyses.byCountry(analysis));
            case MARGIN_BY_PRODUCT -> marginByProduct(analysis);
            case MARGIN_BY_ORDER -> marginByOrder(analysis);
            default -> throw new IllegalArgumentException("Non è un report di vendita: " + type);
        };
    }

    /** Vendite di un intervallo di tempo. */
    static final class Bucket {

        final LocalDate start;
        final SalesTotals totals = new SalesTotals();
        BigDecimal accessories = BigDecimal.ZERO;
        BigDecimal refunded = BigDecimal.ZERO;

        Bucket(LocalDate start) {
            this.start = start;
        }

        void add(SaleData sale) {
            totals.add(sale);
            accessories = accessories.add(sale.accessories());
            refunded = refunded.add(sale.refunded());
        }
    }

    /** Tutti gli intervalli del periodo, anche quelli senza vendite. */
    static List<Bucket> buckets(Analysis analysis, Granularity granularity) {
        Map<LocalDate, Bucket> buckets = new LinkedHashMap<>();
        ReportPeriod period = analysis.period();
        for (LocalDate start = granularity.start(period.from());
                !start.isAfter(period.to());
                start = granularity.next(start)) {
            buckets.put(start, new Bucket(start));
        }
        for (SaleData sale : analysis.sales()) {
            buckets.get(granularity.start(ReportPeriod.day(sale.paidAt()))).add(sale);
        }
        return List.copyOf(buckets.values());
    }

    private static ReportTable byPeriod(Analysis analysis, @Nullable Granularity wanted) {
        ReportPeriod period = analysis.period();
        Granularity granularity = wanted == null ? Granularity.fitting(period.from(), period.to()) : wanted;
        TableBuilder table = new TableBuilder(ReportType.SALES_BY_PERIOD, period.label())
                .text("Periodo")
                .integer("Ordini")
                .integer("Pezzi")
                .money("Totale IVA inclusa")
                .money("Totale senza IVA")
                .money("Di cui spedizione e supplementi")
                .money("Rimborsi già tolti");
        Bucket all = new Bucket(period.from());
        analysis.sales().forEach(all::add);
        buckets(analysis, granularity).forEach(b -> periodRow(table::row, granularity.label(b.start), b));
        periodRow(table::totals, "Totale", all);
        table.note(REFUNDS_NOTE);
        return table.build();
    }

    private static void periodRow(Consumer<@Nullable Object[]> target, String label, Bucket bucket) {
        SalesTotals totals = bucket.totals;
        target.accept(new Object[] {
            label,
            totals.orders(),
            totals.pieces(),
            totals.gross(),
            totals.net(),
            SalesTotals.money(bucket.accessories),
            SalesTotals.money(bucket.refunded)
        });
    }

    private ReportTable byProduct(Analysis analysis) {
        TableBuilder table = salesColumns(
                new TableBuilder(ReportType.SALES_BY_PRODUCT, analysis.period().label())
                        .text("Codice")
                        .text("Prodotto"));
        SalesTotals all = analysis.lineTotals();
        for (Group group : analyses.byProduct(analysis)) {
            SalesTotals t = group.totals();
            table.row(group.code(), group.label(), t.orders(), t.pieces(), t.gross(), t.net(), t.shareOf(all));
        }
        table.totals("Totale", "", all.orders(), all.pieces(), all.gross(), all.net(), null);
        table.note(REFUNDS_NOTE);
        table.note(GOODS_NOTE);
        return table.build();
    }

    private static ReportTable goods(
            ReportType type, Analysis analysis, String name, List<Group> groups, @Nullable String note) {
        TableBuilder table = named(type, analysis, name, groups, analysis.lineTotals());
        table.note(GOODS_NOTE);
        if (note != null) {
            table.note(note);
        }
        return table.build();
    }

    private static ReportTable orders(ReportType type, Analysis analysis, String name, List<Group> groups) {
        TableBuilder table = named(type, analysis, name, groups, analysis.totals());
        table.note("Spedizione e supplementi di pagamento sono compresi.");
        return table.build();
    }

    private static TableBuilder named(
            ReportType type, Analysis analysis, String name, List<Group> groups, SalesTotals all) {
        TableBuilder table =
                salesColumns(new TableBuilder(type, analysis.period().label()).text(name));
        for (Group group : groups) {
            SalesTotals t = group.totals();
            table.row(group.label(), t.orders(), t.pieces(), t.gross(), t.net(), t.shareOf(all));
        }
        table.totals("Totale", all.orders(), all.pieces(), all.gross(), all.net(), null);
        table.note(REFUNDS_NOTE);
        return table;
    }

    private static TableBuilder salesColumns(TableBuilder table) {
        return table.integer("Ordini")
                .integer("Pezzi")
                .money("Vendite IVA inclusa")
                .money("Vendite senza IVA")
                .percent("Quota");
    }

    private ReportTable marginByProduct(Analysis analysis) {
        TableBuilder table = marginColumns(
                new TableBuilder(ReportType.MARGIN_BY_PRODUCT, analysis.period().label())
                        .text("Codice")
                        .text("Prodotto")
                        .integer("Pezzi"));
        for (Group group : analyses.byProduct(analysis)) {
            SalesTotals t = group.totals();
            boolean known = t.hasAllCosts();
            table.row(
                    group.code(),
                    group.label(),
                    t.pieces(),
                    t.net(),
                    known ? t.cost() : null,
                    known ? t.margin() : null,
                    known ? t.marginPercent() : null);
        }
        SalesTotals all = analysis.lineTotals();
        table.totals("Totale", "", all.pieces(), all.net(), all.cost(), all.margin(), all.marginPercent());
        return marginNotes(table, all).build();
    }

    private static ReportTable marginByOrder(Analysis analysis) {
        TableBuilder table = marginColumns(
                new TableBuilder(ReportType.MARGIN_BY_ORDER, analysis.period().label())
                        .text("Ordine")
                        .date("Pagato il")
                        .text("Canale"));
        Map<SaleData, SalesTotals> totals = new LinkedHashMap<>();
        analysis.sales().forEach(sale -> totals.put(sale, new SalesTotals()));
        analysis.lines().forEach(line -> totals.get(line.sale()).add(line));
        totals.forEach((sale, t) -> {
            boolean known = t.hasAllCosts();
            table.row(
                    sale.number(),
                    ReportPeriod.day(sale.paidAt()),
                    SalesAnalysisServiceImpl.channel(sale.channel()),
                    t.net(),
                    known ? t.cost() : null,
                    known ? t.margin() : null,
                    known ? t.marginPercent() : null);
        });
        SalesTotals all = analysis.lineTotals();
        table.totals("Totale", null, "", all.net(), all.cost(), all.margin(), all.marginPercent());
        return marginNotes(table, all).build();
    }

    private static TableBuilder marginColumns(TableBuilder table) {
        return table.money("Ricavi senza IVA").money("Costo").money("Margine").percent("Margine %");
    }

    private static TableBuilder marginNotes(TableBuilder table, SalesTotals all) {
        table.note("Il costo è quello medio ponderato del giorno della vendita. " + GOODS_NOTE);
        if (!all.hasAllCosts()) {
            table.note("Righe vendute senza un costo noto: " + all.linesWithoutCost()
                    + ". Restano senza margine e fuori dal margine totale: per averlo, registra il costo nei carichi"
                    + " di magazzino.");
        }
        return table;
    }
}
