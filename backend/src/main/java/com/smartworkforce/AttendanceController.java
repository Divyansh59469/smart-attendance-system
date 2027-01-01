package com.smartworkforce;

import com.smartworkforce.Models.*;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {
    record View(LocalDate date, Instant checkIn, Instant checkOut) {
        static View of(Attendance a) {
            return new View(a.workDate, a.checkIn, a.checkOut);
        }
    }

    record Summary(String employeeCode, String name, String department, int daysPresent) {}

    private final Repos.Attendances attendances;
    private final Repos.Employees employees;
    private final Support.CurrentUser current;
    private final Support.Audit audit;
    private final Clock clock;

    AttendanceController(Repos.Attendances attendances, Repos.Employees employees,
                         Support.CurrentUser current, Support.Audit audit, Clock clock) {
        this.attendances = attendances;
        this.employees = employees;
        this.current = current;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * SIMULATED fingerprint scan: no real biometric data is read or stored.
     * The first scan of the day checks in, the second checks out.
     */
    @PostMapping("/scan")
    @Transactional
    public View scan() {
        Employee me = current.employee();
        if (!me.biometricRegistered) {
            throw Support.error(HttpStatus.FORBIDDEN, "Fingerprint is not registered");
        }
        LocalDate today = LocalDate.now(clock);
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Attendance record = attendances.findByEmployeeIdAndWorkDate(me.id, today).orElse(null);

        if (record == null) {
            record = new Attendance();
            record.employee = me;
            record.workDate = today;
            record.checkIn = now;
            // A simultaneous second insert fails on the unique constraint (409).
            attendances.saveAndFlush(record);
            audit.log("CHECK_IN", me.employeeCode);
            return View.of(record);
        }
        // Stops an accidental double click from checking out straight away.
        if (record.checkOut == null && record.checkIn.plusSeconds(60).isAfter(now)) {
            throw Support.error(HttpStatus.CONFLICT, "Already checked in. Wait a minute to check out.");
        }
        if (attendances.checkOut(record.id, now) == 0) {
            throw Support.error(HttpStatus.CONFLICT, "Attendance already completed today");
        }
        audit.log("CHECK_OUT", me.employeeCode);
        return new View(record.workDate, record.checkIn, now);
    }

    /** My records for a month, e.g. ?month=2027-01 */
    @GetMapping("/me")
    List<View> mine(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return attendances.findByEmployeeIdAndWorkDateBetweenOrderByWorkDate(
                current.employee().id, month.atDay(1), month.atEndOfMonth())
            .stream().map(View::of).toList();
    }

    /** Monthly report. A manager sees only their own department. */
    @GetMapping("/report")
    @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')")
    List<Summary> report(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        List<Employee> staff = current.get().role == Role.MANAGER
            ? employees.findByActiveTrueAndDepartmentId(current.employee().department.id)
            : employees.findByActiveTrue();
        return staff.stream().map(e -> new Summary(e.employeeCode, e.name, e.department.name,
            attendances.findByEmployeeIdAndWorkDateBetweenOrderByWorkDate(
                e.id, month.atDay(1), month.atEndOfMonth()).size())).toList();
    }
}
