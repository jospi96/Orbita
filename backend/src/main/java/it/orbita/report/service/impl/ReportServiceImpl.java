package it.orbita.report.service.impl;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.report.dto.ReportFile;
import it.orbita.report.dto.ReportQuery;
import it.orbita.report.dto.ReportTable;
import it.orbita.report.model.ReportFormat;
import it.orbita.report.model.ReportType;
import it.orbita.report.service.ReportService;
import it.orbita.report.util.ReportPeriod;
import it.orbita.report.util.ReportWriter;

@Service
@Transactional(readOnly = true)
class ReportServiceImpl implements ReportService {

    private final SalesTablesServiceImpl sales;
    private final StockTablesServiceImpl stock;
    private final Clock clock;

    ReportServiceImpl(SalesTablesServiceImpl sales, StockTablesServiceImpl stock, Clock clock) {
        this.sales = sales;
        this.stock = stock;
        this.clock = clock;
    }

    @Override
    public ReportTable table(ReportType type, ReportQuery query) {
        if (type.scope() != ReportType.Scope.PERIOD) {
            return stock.table(type, query.days());
        }
        return sales.table(type, ReportPeriod.of(query, ReportPeriod.today(clock)), query.granularity());
    }

    @Override
    public ReportFile export(ReportType type, ReportQuery query, ReportFormat format) {
        ReportTable table = table(type, query);
        String days;
        if (type.scope() == ReportType.Scope.PERIOD) {
            ReportPeriod period = ReportPeriod.of(query, ReportPeriod.today(clock));
            days = period.from() + "-" + period.to();
        } else {
            days = ReportPeriod.today(clock).toString();
        }
        byte[] content = switch (format) {
            case CSV -> ReportWriter.csv(table);
            case XLSX -> ReportWriter.xlsx(table);
        };
        return new ReportFile(type.fileName() + "-" + days + "." + format.extension(), format.mediaType(), content);
    }
}
