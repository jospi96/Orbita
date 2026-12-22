package it.orbita.report.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.SaleData;
import it.orbita.ecommerce.service.SalesDataService;
import it.orbita.inventory.service.StockReportService;
import it.orbita.inventory.service.StockService;
import it.orbita.product.dto.BrandResponse;
import it.orbita.product.dto.ProductCategoryResponse;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.BrandService;
import it.orbita.product.service.ProductCategoryService;
import it.orbita.product.service.VariantLookupService;
import it.orbita.report.util.ReportPeriod;
import it.orbita.report.util.SalesTotals;
import it.orbita.report.util.SoldLine;

/** Legge le vendite di un periodo con costi e dati del catalogo, e le raggruppa. */
@Service
@Transactional(readOnly = true)
class SalesAnalysisServiceImpl {

    static final String NO_CATEGORY = "Senza categoria";
    static final String NO_BRAND = "Senza marchio";

    private final SalesDataService sales;
    private final StockReportService stockReports;
    private final StockService stock;
    private final VariantLookupService variants;
    private final ProductCategoryService categories;
    private final BrandService brands;

    SalesAnalysisServiceImpl(
            SalesDataService sales,
            StockReportService stockReports,
            StockService stock,
            VariantLookupService variants,
            ProductCategoryService categories,
            BrandService brands) {
        this.sales = sales;
        this.stockReports = stockReports;
        this.stock = stock;
        this.variants = variants;
        this.categories = categories;
        this.brands = brands;
    }

    /** Vendite di un periodo. */
    record Analysis(ReportPeriod period, List<SaleData> sales, List<SoldLine> lines) {

        SalesTotals totals() {
            SalesTotals totals = new SalesTotals();
            sales.forEach(totals::add);
            return totals;
        }

        SalesTotals lineTotals() {
            SalesTotals totals = new SalesTotals();
            lines.forEach(totals::add);
            return totals;
        }
    }

    /** Una voce raggruppata: il codice c'e' solo per i prodotti. */
    record Group(String code, String label, SalesTotals totals) {}

    Analysis analyze(ReportPeriod period) {
        List<SaleData> sold = sales.sales(period.start(), period.end());
        Set<UUID> ids = sold.stream()
                .flatMap(sale -> sale.lines().stream())
                .map(SaleData.Line::variantId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, VariantSummary> catalog =
                variants.find(ids).stream().collect(Collectors.toMap(VariantSummary::id, Function.identity()));
        Map<UUID, BigDecimal> averages = stock.averageCosts(ids);
        Map<String, Map<UUID, BigDecimal>> atSale =
                stockReports.saleCosts(sold.stream().map(SaleData::number).toList());
        List<SoldLine> lines = new ArrayList<>();
        for (SaleData sale : sold) {
            Map<UUID, BigDecimal> costs = atSale.getOrDefault(sale.number(), Map.of());
            for (SaleData.Line line : sale.lines()) {
                UUID id = line.variantId();
                BigDecimal cost = id == null ? null : costs.getOrDefault(id, averages.get(id));
                lines.add(new SoldLine(
                        sale, line, cost == null ? line.unitCost() : cost, id == null ? null : catalog.get(id)));
            }
        }
        return new Analysis(period, sold, lines);
    }

    List<Group> byProduct(Analysis analysis) {
        // Le righe libere non hanno codice: si raggruppano per descrizione.
        return group(analysis, line -> {
            String code = line.line().variantId() == null ? "" : line.line().productCode();
            return List.of(new Group(code, line.line().title(), new SalesTotals()));
        });
    }

    /** Un prodotto in piu' categorie conta in ognuna. */
    List<Group> byCategory(Analysis analysis) {
        Map<UUID, String> paths = categories.list().stream()
                .collect(Collectors.toMap(ProductCategoryResponse::id, ProductCategoryResponse::path));
        return group(analysis, line -> {
            Set<UUID> ids = line.variant() == null ? Set.of() : line.variant().categoryIds();
            List<Group> groups = ids.stream()
                    .map(paths::get)
                    .filter(Objects::nonNull)
                    .map(SalesAnalysisServiceImpl::named)
                    .toList();
            return groups.isEmpty() ? List.of(named(NO_CATEGORY)) : groups;
        });
    }

    List<Group> byBrand(Analysis analysis) {
        Map<UUID, String> names =
                brands.list().stream().collect(Collectors.toMap(BrandResponse::id, BrandResponse::name));
        return group(analysis, line -> {
            UUID brand = line.variant() == null ? null : line.variant().brandId();
            return List.of(named(brand == null ? NO_BRAND : names.getOrDefault(brand, NO_BRAND)));
        });
    }

    List<Group> byChannel(Analysis analysis) {
        return groupOrders(analysis, SalesAnalysisServiceImpl::channel);
    }

    List<Group> byCountry(Analysis analysis) {
        return groupOrders(analysis, sale -> Locale.of("", sale.country()).getDisplayCountry(Locale.ITALIAN));
    }

    /** Ogni marketplace e' un canale a se'. */
    static String channel(SaleData sale) {
        return switch (sale.channel()) {
            case SHOP -> "Negozio online";
            case QUOTE -> "Preventivi";
            case MARKETPLACE -> Objects.requireNonNullElse(sale.marketplace(), "Marketplace");
        };
    }

    private static Group named(String label) {
        return new Group("", label, new SalesTotals());
    }

    private static List<Group> group(Analysis analysis, Function<SoldLine, List<Group>> keys) {
        Map<String, Group> groups = new HashMap<>();
        for (SoldLine line : analysis.lines()) {
            for (Group key : keys.apply(line)) {
                // Con il codice conta solo quello: il titolo puo' cambiare nel tempo.
                String id = key.code().isEmpty() ? "/" + key.label() : key.code();
                groups.computeIfAbsent(id, k -> key).totals().add(line);
            }
        }
        return ranked(groups);
    }

    private static List<Group> groupOrders(Analysis analysis, Function<SaleData, String> name) {
        Map<String, Group> groups = new HashMap<>();
        for (SaleData sale : analysis.sales()) {
            groups.computeIfAbsent(name.apply(sale), SalesAnalysisServiceImpl::named)
                    .totals()
                    .add(sale);
        }
        return ranked(groups);
    }

    private static List<Group> ranked(Map<String, Group> groups) {
        return groups.values().stream()
                .sorted(Comparator.comparing((Group g) -> g.totals().gross())
                        .reversed()
                        .thenComparing(Group::label))
                .toList();
    }
}
