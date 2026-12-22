package it.orbita.report.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.report.dto.DashboardResponse;
import it.orbita.report.dto.ReportQuery;
import it.orbita.report.model.Granularity;
import it.orbita.report.service.DashboardService;
import it.orbita.report.service.impl.SalesAnalysisServiceImpl.Analysis;
import it.orbita.report.service.impl.SalesAnalysisServiceImpl.Group;
import it.orbita.report.util.ReportPeriod;
import it.orbita.report.util.SalesTotals;

@Service
@Transactional(readOnly = true)
class DashboardServiceImpl implements DashboardService {

    /** Oltre queste voci un grafico a barre non si legge: il resto sta nei report. */
    private static final int MAX_SLICES = 8;

    private final SalesAnalysisServiceImpl analyses;
    private final StockTablesServiceImpl stock;
    private final Clock clock;

    DashboardServiceImpl(SalesAnalysisServiceImpl analyses, StockTablesServiceImpl stock, Clock clock) {
        this.analyses = analyses;
        this.stock = stock;
        this.clock = clock;
    }

    @Override
    public DashboardResponse dashboard(ReportQuery query) {
        ReportPeriod period = ReportPeriod.of(query, ReportPeriod.today(clock));
        Granularity granularity = Granularity.fitting(period.from(), period.to());
        Analysis current = analyses.analyze(period);
        return new DashboardResponse(
                period.from(),
                period.to(),
                granularity,
                totals(current),
                totals(analyses.analyze(period.previous())),
                SalesTablesServiceImpl.buckets(current, granularity).stream()
                        .map(b -> new DashboardResponse.SalesPoint(
                                b.start, granularity.label(b.start), b.totals.gross(), b.totals.orders()))
                        .toList(),
                slices(analyses.byProduct(current)),
                slices(analyses.byCategory(current)),
                slices(analyses.byBrand(current)),
                slices(analyses.byChannel(current)),
                slices(analyses.byCountry(current)),
                stock.summary());
    }

    private static DashboardResponse.PeriodTotals totals(Analysis analysis) {
        SalesTotals all = analysis.totals();
        SalesTotals goods = analysis.lineTotals();
        BigDecimal average = all.orders() == 0
                ? SalesTotals.money(BigDecimal.ZERO)
                : all.gross().divide(BigDecimal.valueOf(all.orders()), 2, RoundingMode.HALF_UP);
        return new DashboardResponse.PeriodTotals(
                all.gross(), all.orders(), all.pieces(), average, goods.margin(), goods.marginPercent());
    }

    private static List<DashboardResponse.SalesSlice> slices(List<Group> groups) {
        return groups.stream()
                .limit(MAX_SLICES)
                .map(g -> new DashboardResponse.SalesSlice(
                        g.label(), g.totals().gross(), g.totals().pieces()))
                .toList();
    }
}
