package it.orbita.payroll.service.impl;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.payroll.dao.LocalDuesRepository;
import it.orbita.payroll.dao.YearOpeningRepository;
import it.orbita.payroll.dto.LocalDuesDto;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.entity.LocalDues;
import it.orbita.payroll.entity.YearOpening;
import it.orbita.payroll.util.SlipSnapshot;
import it.orbita.payroll.util.YearPosition;

/** Porta nell'anno nuovo quello che dicembre ha calcolato: addizionali da trattenere e TFR accantonato. */
@Service
@Transactional
class YearTurnServiceImpl {

    private final LocalDuesRepository dues;
    private final YearOpeningRepository openings;

    YearTurnServiceImpl(LocalDuesRepository dues, YearOpeningRepository openings) {
        this.dues = dues;
        this.openings = openings;
    }

    void open(int year, List<SlipSnapshot> december) {
        for (SlipSnapshot snapshot : december) {
            SlipResponse slip = snapshot.slip();
            LocalDuesDto next = slip.nextDues();
            BigDecimal fund = slip.severanceFund();
            if (next == null || fund == null) {
                continue;
            }
            LocalDues due = dues.findByEmployeeIdAndYear(slip.employeeId(), year)
                    .orElseGet(() -> new LocalDues(slip.employeeId(), year));
            due.update(next.region(), next.town(), next.townAdvance());
            dues.save(due);
            YearOpening opening = openings.findByEmployeeIdAndYear(slip.employeeId(), year)
                    .orElseGet(() -> new YearOpening(slip.employeeId(), year));
            opening.update(1, YearPosition.ZERO, fund);
            openings.save(opening);
        }
    }
}
