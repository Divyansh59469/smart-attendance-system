package com.smartworkforce;

import com.smartworkforce.Models.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Database access. */
public final class Repos {
    private Repos() {}

    public interface Departments extends JpaRepository<Department, Long> {
        boolean existsByNameIgnoreCase(String name);
    }

    public interface Employees extends JpaRepository<Employee, Long> {
        boolean existsByEmployeeCodeIgnoreCase(String employeeCode);
        boolean existsByEmailIgnoreCase(String email);
        boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
        List<Employee> findByActiveTrue();
        List<Employee> findByActiveTrueAndDepartmentId(Long departmentId);

        @Query("""
               select e from Employee e
               where e.active = :active
                 and (lower(e.name) like lower(concat('%', :q, '%'))
                      or lower(e.employeeCode) like lower(concat('%', :q, '%')))
               """)
        Page<Employee> search(@Param("q") String q, @Param("active") boolean active, Pageable pageable);
    }

    public interface Users extends JpaRepository<AppUser, Long> {
        Optional<AppUser> findByUsername(String username);
        Optional<AppUser> findByEmployeeId(Long employeeId);
        boolean existsByUsername(String username);
    }

    public interface Attendances extends JpaRepository<Attendance, Long> {
        Optional<Attendance> findByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);
        List<Attendance> findByEmployeeIdAndWorkDateBetweenOrderByWorkDate(Long employeeId, LocalDate from, LocalDate to);

        /** Updates only if not already checked out, so a double click cannot overwrite the time. */
        @Modifying(clearAutomatically = true)
        @Query("update Attendance a set a.checkOut = :time where a.id = :id and a.checkOut is null")
        int checkOut(@Param("id") Long id, @Param("time") Instant time);
    }

    public interface Leaves extends JpaRepository<LeaveRequest, Long> {
        List<LeaveRequest> findByEmployeeIdOrderByFromDateDesc(Long employeeId);
        List<LeaveRequest> findByStatusOrderByFromDate(LeaveStatus status);
        List<LeaveRequest> findByEmployeeIdAndStatus(Long employeeId, LeaveStatus status);
    }

    public interface Salaries extends JpaRepository<SalaryHistory, Long> {
        List<SalaryHistory> findByEmployeeIdOrderByChangedAtDesc(Long employeeId);
    }

    public interface Audits extends JpaRepository<AuditLog, Long> {
        List<AuditLog> findTop100ByOrderByCreatedAtDesc();
    }
}
