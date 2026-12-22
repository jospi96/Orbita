package it.orbita.payroll.service.impl;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.ClosedSlipRepository;
import it.orbita.payroll.dao.PayrollMonthRepository;
import it.orbita.payroll.dto.MySlip;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipTotals;
import it.orbita.payroll.entity.PayrollMonth;
import it.orbita.payroll.model.SlipKind;
import it.orbita.payroll.service.MyPayslipService;
import it.orbita.payroll.util.SlipPdf;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.table.TableFile;
import it.orbita.workforce.service.TeamService;

@Service
@Transactional(readOnly = true)
class MyPayslipServiceImpl implements MyPayslipService {

    private final TeamService team;
    private final PayrollMonthRepository months;
    private final ClosedSlipRepository slips;
    private final ClosedSlipServiceImpl closed;
    private final PayrollSettingsServiceImpl settings;

    MyPayslipServiceImpl(
            TeamService team,
            PayrollMonthRepository months,
            ClosedSlipRepository slips,
            ClosedSlipServiceImpl closed,
            PayrollSettingsServiceImpl settings) {
        this.team = team;
        this.months = months;
        this.slips = slips;
        this.closed = closed;
        this.settings = settings;
    }

    @Override
    public List<MySlip> mine() {
        Map<LocalDate, PayrollMonth> published = months.findByPublishedAtIsNotNullOrderByMonthDesc().stream()
                .collect(Collectors.toMap(PayrollMonth::getMonth, Function.identity()));
        return slips.findByEmployeeIdOrderByMonthDescPosition(team.me().id()).stream()
                .filter(slip -> published.containsKey(slip.getMonth()))
                .map(slip -> {
                    SlipTotals totals = closed.read(slip).slip().totals();
                    return new MySlip(
                            slip.getMonth(),
                            slip.getKind(),
                            totals.gross(),
                            totals.net(),
                            published.get(slip.getMonth()).isOfficial());
                })
                .toList();
    }

    @Override
    public TableFile pdf(LocalDate month, SlipKind kind) {
        UUID me = team.me().id();
        PayrollMonth published = months.findByMonth(month.withDayOfMonth(1))
                .filter(PayrollMonth::isPublished)
                .orElseThrow(() -> new ResourceNotFoundException("Cedolino", me));
        SlipResponse slip = slips.findByEmployeeIdOrderByMonthDescPosition(me).stream()
                .filter(found -> found.getMonth().equals(published.getMonth()) && found.getKind() == kind)
                .findFirst()
                .map(found -> closed.read(found).slip())
                .orElseThrow(() -> new ResourceNotFoundException("Cedolino", me));
        return SlipPdf.file(settings.company(), slip, published.isOfficial(), true);
    }
}
