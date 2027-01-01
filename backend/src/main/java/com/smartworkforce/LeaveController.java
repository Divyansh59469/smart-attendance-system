package com.smartworkforce;

import com.smartworkforce.Models.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leaves")
public class LeaveController {
    record Apply(@NotNull LocalDate fromDate, @NotNull LocalDate toDate,
                 @NotBlank @Size(max = 500) String reason) {}

    record View(Long id, String employeeCode, String name, LocalDate fromDate, LocalDate toDate,
                String reason, LeaveStatus status, String decidedBy) {
        static View of(LeaveRequest l) {
            return new View(l.id, l.employee.employeeCode, l.employee.name, l.fromDate, l.toDate,
                l.reason, l.status, l.decidedBy);
        }
    }

    private final Repos.Leaves leaves;
    private final Support.CurrentUser current;
    private final Support.Audit audit;

    LeaveController(Repos.Leaves leaves, Support.CurrentUser current, Support.Audit audit) {
        this.leaves = leaves;
        this.current = current;
        this.audit = audit;
    }

    @PostMapping
    @Transactional
    public View apply(@Valid @RequestBody Apply r) {
        Employee me = current.employee();
        if (r.toDate().isBefore(r.fromDate())) {
            throw Support.error(HttpStatus.BAD_REQUEST, "End date is before start date");
        }
        boolean overlaps = leaves.findByEmployeeIdOrderByFromDateDesc(me.id).stream()
            .filter(l -> l.status != LeaveStatus.REJECTED)
            .anyMatch(l -> !r.fromDate().isAfter(l.toDate) && !r.toDate().isBefore(l.fromDate));
        if (overlaps) {
            throw Support.error(HttpStatus.CONFLICT, "You already have leave on these dates");
        }
        LeaveRequest l = new LeaveRequest();
        l.employee = me;
        l.fromDate = r.fromDate();
        l.toDate = r.toDate();
        l.reason = r.reason();
        leaves.save(l);
        audit.log("LEAVE_APPLIED", me.employeeCode);
        return View.of(l);
    }

    @GetMapping("/me")
    List<View> mine() {
        return leaves.findByEmployeeIdOrderByFromDateDesc(current.employee().id)
            .stream().map(View::of).toList();
    }

    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')")
    List<View> pending() {
        return leaves.findByStatusOrderByFromDate(LeaveStatus.PENDING).stream()
            .filter(this::canDecide)
            .map(View::of).toList();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')")
    @Transactional
    public View approve(@PathVariable Long id) {
        return decide(id, LeaveStatus.APPROVED);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')")
    @Transactional
    public View reject(@PathVariable Long id) {
        return decide(id, LeaveStatus.REJECTED);
    }

    private View decide(Long id, LeaveStatus status) {
        LeaveRequest l = leaves.findById(id)
            .orElseThrow(() -> Support.error(HttpStatus.NOT_FOUND, "Leave request not found"));
        if (!canDecide(l)) {
            throw Support.error(HttpStatus.FORBIDDEN, "You cannot decide this request");
        }
        if (l.status != LeaveStatus.PENDING) {
            throw Support.error(HttpStatus.CONFLICT, "Request already decided");
        }
        l.status = status;
        l.decidedBy = current.get().username;
        audit.log("LEAVE_" + status, l.employee.employeeCode);
        return View.of(l);
    }

    /** No one approves their own leave; a manager handles only their department. */
    private boolean canDecide(LeaveRequest l) {
        AppUser me = current.get();
        if (me.employee != null && me.employee.id.equals(l.employee.id)) return false;
        return me.role != Role.MANAGER
            || (me.employee != null && me.employee.department.id.equals(l.employee.department.id));
    }
}
