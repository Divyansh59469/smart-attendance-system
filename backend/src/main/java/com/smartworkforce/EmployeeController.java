package com.smartworkforce;

import com.smartworkforce.Models.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/employees")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
public class EmployeeController {
    record NewEmployee(
        @NotBlank String employeeCode,
        @NotBlank String name,
        @NotBlank @Email String email,
        @NotNull Long departmentId,
        @NotNull @Positive BigDecimal salary,
        LocalDate joinDate,
        @NotBlank String username,
        @NotBlank @Size(min = 8, max = 60) String password,
        @NotNull Role role) {}

    record Update(
        @NotBlank String name,
        @NotBlank @Email String email,
        @NotNull Long departmentId) {}

    record View(Long id, String employeeCode, String name, String email, String department,
                BigDecimal salary, LocalDate joinDate, boolean active) {
        static View of(Employee e) {
            return new View(e.id, e.employeeCode, e.name, e.email, e.department.name,
                e.salary, e.joinDate, e.active);
        }
    }

    record PageView(List<View> items, int page, int totalPages, long totalItems) {}

    private final Repos.Employees employees;
    private final Repos.Departments departments;
    private final Repos.Users users;
    private final PasswordEncoder passwords;
    private final Support.CurrentUser current;
    private final Support.Audit audit;

    EmployeeController(Repos.Employees employees, Repos.Departments departments, Repos.Users users,
                       PasswordEncoder passwords, Support.CurrentUser current, Support.Audit audit) {
        this.employees = employees;
        this.departments = departments;
        this.users = users;
        this.passwords = passwords;
        this.current = current;
        this.audit = audit;
    }

    @GetMapping
    PageView search(@RequestParam(defaultValue = "") String q,
                    @RequestParam(defaultValue = "true") boolean active,
                    @RequestParam(defaultValue = "0") int page,
                    @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
            Sort.by("employeeCode"));
        Page<Employee> result = employees.search(q.trim(), active, pageable);
        return new PageView(result.map(View::of).getContent(), result.getNumber(),
            result.getTotalPages(), result.getTotalElements());
    }

    @PostMapping
    @Transactional
    public View create(@Valid @RequestBody NewEmployee r) {
        requireAllowed(r.role());
        if (employees.existsByEmployeeCodeIgnoreCase(r.employeeCode().trim())) {
            throw Support.error(HttpStatus.CONFLICT, "Employee ID already exists");
        }
        if (employees.existsByEmailIgnoreCase(r.email())) {
            throw Support.error(HttpStatus.CONFLICT, "Email already exists");
        }
        if (users.existsByUsername(r.username())) {
            throw Support.error(HttpStatus.CONFLICT, "Username already exists");
        }

        Employee e = new Employee();
        e.employeeCode = r.employeeCode().trim().toUpperCase();
        e.name = r.name().trim();
        e.email = r.email().toLowerCase();
        e.department = department(r.departmentId());
        e.salary = r.salary();
        e.joinDate = r.joinDate() != null ? r.joinDate() : LocalDate.now();
        employees.save(e);

        AppUser user = new AppUser();
        user.username = r.username();
        user.passwordHash = passwords.encode(r.password());
        user.role = r.role();
        user.employee = e;
        users.save(user);

        audit.log("EMPLOYEE_CREATED", e.employeeCode);
        return View.of(e);
    }

    @PutMapping("/{id}")
    @Transactional
    public View update(@PathVariable Long id, @Valid @RequestBody Update r) {
        Employee e = managed(id);
        if (employees.existsByEmailIgnoreCaseAndIdNot(r.email(), id)) {
            throw Support.error(HttpStatus.CONFLICT, "Email already exists");
        }
        e.name = r.name().trim();
        e.email = r.email().toLowerCase();
        e.department = department(r.departmentId());
        audit.log("EMPLOYEE_UPDATED", e.employeeCode);
        return View.of(e);
    }

    /** Soft delete: the record stays and can be restored. */
    @DeleteMapping("/{id}")
    @Transactional
    public View deactivate(@PathVariable Long id) {
        return setActive(id, false);
    }

    @PostMapping("/{id}/restore")
    @Transactional
    public View restore(@PathVariable Long id) {
        return setActive(id, true);
    }

    private View setActive(Long id, boolean active) {
        Employee e = managed(id);
        AppUser me = current.get();
        if (me.employee != null && me.employee.id.equals(id)) {
            throw Support.error(HttpStatus.BAD_REQUEST, "You cannot deactivate yourself");
        }
        e.active = active;
        audit.log(active ? "EMPLOYEE_RESTORED" : "EMPLOYEE_DEACTIVATED", e.employeeCode);
        return View.of(e);
    }

    /** Only an admin may manage admin and HR accounts. */
    private void requireAllowed(Role target) {
        if (current.get().role != Role.ADMIN && (target == Role.ADMIN || target == Role.HR)) {
            throw Support.error(HttpStatus.FORBIDDEN, "Only an admin can manage this account");
        }
    }

    private Employee managed(Long id) {
        Employee e = employees.findById(id)
            .orElseThrow(() -> Support.error(HttpStatus.NOT_FOUND, "Employee not found"));
        users.findByEmployeeId(id).ifPresent(u -> requireAllowed(u.role));
        return e;
    }

    private Department department(Long id) {
        return departments.findById(id)
            .orElseThrow(() -> Support.error(HttpStatus.NOT_FOUND, "Department not found"));
    }
}
