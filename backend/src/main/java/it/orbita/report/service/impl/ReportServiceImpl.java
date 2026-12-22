package it.orbita.report.service.impl;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.report.dto.ReportQuery;
import it.orbita.report.model.ReportType;
import it.orbita.report.service.ReportService;
import it.orbita.report.util.ReportPeriod;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;
import it.orbita.shared.table.TableWriter;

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
    public DataTable table(ReportType type, ReportQuery query) {
        if (type.scope() != ReportType.Scope.PERIOD) {
            return stock.table(type, query.days());
        }
        return sales.table(type, ReportPeriod.of(query, ReportPeriod.today(clock)), query.granularity());
    }

    @Override
    public TableFile export(ReportType type, ReportQuery query, TableFormat format) {
        DataTable table = table(type, query);
        String days;
        if (type.scope() == ReportType.Scope.PERIOD) {
            ReportPeriod period = ReportPeriod.of(query, ReportPeriod.today(clock));
            days = period.from() + "-" + period.to();
        } else {
            days = ReportPeriod.today(clock).toString();
        }
        return new TableFile(
                type.fileName() + "-" + days + "." + format.extension(),
                format.mediaType(),
                TableWriter.write(table, format));
    }
}
