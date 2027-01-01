package com.smartworkforce;

import com.smartworkforce.Models.Department;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/departments")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
public class DepartmentController {
    record NewDepartment(@NotBlank String name) {}

    private final Repos.Departments departments;
    private final Support.Audit audit;

    DepartmentController(Repos.Departments departments, Support.Audit audit) {
        this.departments = departments;
        this.audit = audit;
    }

    @GetMapping
    List<Department> all() {
        return departments.findAll();
    }

    @PostMapping
    @Transactional
    public Department create(@Valid @RequestBody NewDepartment request) {
        String name = request.name().trim();
        if (departments.existsByNameIgnoreCase(name)) {
            throw Support.error(HttpStatus.CONFLICT, "Department already exists");
        }
        Department d = new Department();
        d.name = name;
        departments.save(d);
        audit.log("DEPARTMENT_CREATED", name);
        return d;
    }
}
