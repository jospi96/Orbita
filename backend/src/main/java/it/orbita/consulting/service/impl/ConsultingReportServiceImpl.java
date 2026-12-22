package it.orbita.consulting.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Locale;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dto.ConsultingReportQuery;
import it.orbita.consulting.model.ConsultingReportType;
import it.orbita.consulting.service.ConsultingReportService;
import it.orbita.consulting.util.MonthRange;
import it.orbita.identity.model.Permission;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;
import it.orbita.shared.table.TableWriter;

@Service
@Transactional(readOnly = true)
class ConsultingReportServiceImpl implements ConsultingReportService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private static final int WEEKS = 8;
    private static final int MAX_WEEKS = 26;

    private final MarginTablesServiceImpl margins;
    private final CapacityTablesServiceImpl capacity;
    private final Clock clock;

    ConsultingReportServiceImpl(MarginTablesServiceImpl margins, CapacityTablesServiceImpl capacity, Clock clock) {
        this.margins = margins;
        this.capacity = capacity;
        this.clock = clock;
    }

    @Override
    public DataTable table(ConsultingReportType type, ConsultingReportQuery query) {
        if (type.showsCosts() && !CurrentUser.hasAuthority(Permission.SALARIES_MANAGE.name())) {
            throw new AccessDeniedException("I margini vogliono il permesso sugli stipendi");
        }
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        MonthRange months = MonthRange.of(query.from(), query.to(), today);
        return switch (type) {
            case MARGIN_BY_PROJECT -> margins.byProject(months);
            case MARGIN_BY_CONSULTANT -> margins.byConsultant(months);
            case UTILIZATION -> capacity.utilization(months, today);
            case AVAILABILITY ->
                capacity.availability(today, query.weeks() == null ? WEEKS : Math.clamp(query.weeks(), 1, MAX_WEEKS));
        };
    }

    @Override
    public TableFile export(ConsultingReportType type, ConsultingReportQuery query, TableFormat format) {
        DataTable table = table(type, query);
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        MonthRange months = MonthRange.of(query.from(), query.to(), today);
        String when = type == ConsultingReportType.AVAILABILITY
                ? today.toString()
                : YearMonth.from(months.first()) + "_" + YearMonth.from(months.last());
        String name = type.title().toLowerCase(Locale.ITALIAN).replace(' ', '-') + "-" + when;
        return new TableFile(name + "." + format.extension(), format.mediaType(), TableWriter.write(table, format));
    }
}
