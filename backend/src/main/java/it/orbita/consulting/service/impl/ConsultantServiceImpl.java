package it.orbita.consulting.service.impl;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.service.EmployeeService;

/** Nomi delle persone di Gestione personale per offerte e commesse. */
@Service
class ConsultantServiceImpl {

    private final EmployeeService employees;

    ConsultantServiceImpl(EmployeeService employees) {
        this.employees = employees;
    }

    Map<UUID, String> names() {
        return employees.directory().stream().collect(Collectors.toMap(EmployeeSummary::id, EmployeeSummary::name));
    }

    /** Lo stesso id, dopo aver controllato che la persona esista. */
    static @Nullable UUID requireId(Map<UUID, String> names, @Nullable UUID employeeId, ConsultingErrorCode error) {
        require(names, employeeId, error);
        return employeeId;
    }

    /** Nome della persona scelta; nullo se non ne e' stata scelta una. */
    static @Nullable String require(Map<UUID, String> names, @Nullable UUID employeeId, ConsultingErrorCode error) {
        if (employeeId == null) {
            return null;
        }
        String name = names.get(employeeId);
        if (name == null) {
            throw new BusinessRuleException(error, "Una delle persone scelte non e' in Gestione personale");
        }
        return name;
    }
}
