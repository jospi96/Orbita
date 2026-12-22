package it.orbita.payroll.service.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

import it.orbita.payroll.dao.ClosedSlipRepository;
import it.orbita.payroll.dao.PayrollMonthRepository;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.entity.ClosedSlip;
import it.orbita.payroll.exception.PayrollErrorCode;
import it.orbita.payroll.util.SlipSnapshot;
import it.orbita.shared.exception.BusinessRuleException;

/** Conserva i cedolini dei mesi chiusi. */
@Service
@Transactional(readOnly = true)
class ClosedSlipServiceImpl {

    private final PayrollMonthRepository months;
    private final ClosedSlipRepository slips;
    private final JsonMapper json;

    ClosedSlipServiceImpl(PayrollMonthRepository months, ClosedSlipRepository slips, JsonMapper json) {
        this.months = months;
        this.slips = slips;
        this.json = json;
    }

    /** Cedolini di un mese chiuso; vuoto se il mese e' aperto. */
    Optional<List<SlipSnapshot>> of(LocalDate month) {
        return months.findByMonth(month.withDayOfMonth(1))
                .map(closed -> slips.findByMonthOrderByPosition(closed.getMonth()).stream()
                        .map(this::read)
                        .toList());
    }

    SlipSnapshot read(ClosedSlip slip) {
        return json.readValue(slip.getContent(), SlipSnapshot.class);
    }

    @Transactional
    void save(LocalDate month, List<SlipSnapshot> snapshots) {
        List<ClosedSlip> saved = new ArrayList<>();
        for (SlipSnapshot snapshot : snapshots) {
            SlipResponse slip = snapshot.slip();
            saved.add(new ClosedSlip(
                    month, slip.employeeId(), slip.kind(), saved.size(), json.writeValueAsString(snapshot)));
        }
        slips.saveAll(saved);
    }

    @Transactional
    void delete(LocalDate month) {
        slips.deleteByMonth(month);
    }

    void requireOpen(LocalDate month) {
        if (months.findByMonth(month.withDayOfMonth(1)).isPresent()) {
            throw new BusinessRuleException(
                    PayrollErrorCode.MONTH_CLOSED, "Il mese è chiuso: i cedolini non si possono più cambiare");
        }
    }
}
