package com.smartworkforce;

import com.smartworkforce.Models.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class PayrollController {
    /** departmentId is optional: leave it out to raise everyone. */
    record Increment(Long departmentId,
                     @NotNull @DecimalMin("0.01") @DecimalMax("100") BigDecimal percent) {}

    record Payslip(String employeeCode, String name, BigDecimal salary, int workingDays,
                   int absentDays, BigDecimal deduction, BigDecimal netPay) {}

    record History(BigDecimal oldSalary, BigDecimal newSalary, String changedBy, Instant changedAt) {}

    private final Repos.Employees employees;
    private final Repos.Attendances attendances;
    private final Repos.Leaves leaves;
    private final Repos.Salaries salaries;
    private final Repos.Audits audits;
    private final Support.CurrentUser current;
    private final Support.Audit audit;
    private final Clock clock;

    PayrollController(Repos.Employees employees, Repos.Attendances attendances, Repos.Leaves leaves,
                      Repos.Salaries salaries, Repos.Audits audits, Support.CurrentUser current,
                      Support.Audit audit, Clock clock) {
        this.employees = employees;
        this.attendances = attendances;
        this.leaves = leaves;
        this.salaries = salaries;
        this.audits = audits;
        this.current = current;
        this.audit = audit;
        this.clock = clock;
    }

    /** Bulk salary update in one transaction: all succeed or none do. */
    @PostMapping("/payroll/increment")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    @Transactional
    public Map<String, Integer> increment(@Valid @RequestBody Increment r) {
        List<Employee> staff = r.departmentId() == null
            ? employees.findByActiveTrue()
            : employees.findByActiveTrueAndDepartmentId(r.departmentId());
        BigDecimal factor = BigDecimal.ONE.add(r.percent().movePointLeft(2));
        String by = current.get().username;

        for (Employee e : staff) {
            SalaryHistory h = new SalaryHistory();
            h.employee = e;
            h.oldSalary = e.salary;
            e.salary = e.salary.multiply(factor).setScale(2, RoundingMode.HALF_UP);
            h.newSalary = e.salary;
            h.changedBy = by;
            salaries.save(h);
        }
        audit.log("BULK_INCREMENT", r.percent() + "% for " + staff.size() + " employees");
        return Map.of("updated", staff.size());
    }

    @GetMapping("/payroll/me")
    Payslip myPayslip(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return payslip(current.employee(), month);
    }

    @GetMapping("/payroll/report")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    List<Payslip> report(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return employees.findByActiveTrue().stream().map(e -> payslip(e, month)).toList();
    }

    @GetMapping("/payroll/history/{employeeId}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    List<History> history(@PathVariable Long employeeId) {
        return salaries.findByEmployeeIdOrderByChangedAtDesc(employeeId).stream()
            .map(h -> new History(h.oldSalary, h.newSalary, h.changedBy, h.changedAt)).toList();
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasRole('ADMIN')")
    List<AuditLog> auditLogs() {
        return audits.findTop100ByOrderByCreatedAtDesc();
    }

    /**
     * Working days are Monday to Friday (holidays are not modelled). A past working
     * day with no attendance and no approved leave is deducted. Uses the current
     * salary, so this is an estimate for months before an increment.
     */
    private Payslip payslip(Employee e, YearMonth month) {
        LocalDate today = LocalDate.now(clock);
        Set<LocalDate> covered = new HashSet<>();
        attendances.findByEmployeeIdAndWorkDateBetweenOrderByWorkDate(
                e.id, month.atDay(1), month.atEndOfMonth())
            .forEach(a -> covered.add(a.workDate));
        for (LeaveRequest l : leaves.findByEmployeeIdAndStatus(e.id, LeaveStatus.APPROVED)) {
            l.fromDate.datesUntil(l.toDate.plusDays(1)).forEach(covered::add);
        }

        int working = 0;
        int absent = 0;
        int beforeJoining = 0;
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            DayOfWeek dow = date.getDayOfWeek();
            if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) continue;
            working++;
            if (date.isBefore(e.joinDate)) beforeJoining++;
            else if (date.isBefore(today) && !covered.contains(date)) absent++;
        }
        if (working == 0) throw Support.error(HttpStatus.BAD_REQUEST, "No working days");

        BigDecimal deduction = e.salary.multiply(BigDecimal.valueOf(absent + beforeJoining))
            .divide(BigDecimal.valueOf(working), 2, RoundingMode.HALF_UP);
        return new Payslip(e.employeeCode, e.name, e.salary, working, absent,
            deduction, e.salary.subtract(deduction));
    }
}
