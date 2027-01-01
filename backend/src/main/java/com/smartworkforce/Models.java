package com.smartworkforce;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** All database tables. */
public final class Models {
    private Models() {}

    public enum Role { ADMIN, HR, MANAGER, EMPLOYEE }

    public enum LeaveStatus { PENDING, APPROVED, REJECTED }

    @Entity(name = "Department")
    @Table(name = "departments")
    public static class Department {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;
        @Column(nullable = false, unique = true)
        public String name;
    }

    @Entity(name = "Employee")
    @Table(name = "employees", indexes = @Index(columnList = "name"))
    public static class Employee {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;
        @Column(nullable = false, unique = true)
        public String employeeCode;
        @Column(nullable = false)
        public String name;
        @Column(nullable = false, unique = true)
        public String email;
        @ManyToOne(optional = false)
        public Department department;
        @Column(nullable = false, precision = 12, scale = 2)
        public BigDecimal salary;
        @Column(nullable = false)
        public LocalDate joinDate;
        public boolean active = true;
        public boolean biometricRegistered = true;
    }

    @Entity(name = "AppUser")
    @Table(name = "users")
    public static class AppUser {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;
        @Column(nullable = false, unique = true)
        public String username;
        @Column(nullable = false)
        public String passwordHash;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false)
        public Role role;
        @OneToOne
        public Employee employee; // null for the built-in admin
    }

    @Entity(name = "Attendance")
    @Table(name = "attendance",
           uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "work_date"}))
    public static class Attendance {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;
        @ManyToOne(optional = false)
        @JoinColumn(name = "employee_id")
        public Employee employee;
        @Column(name = "work_date", nullable = false)
        public LocalDate workDate;
        @Column(nullable = false)
        public Instant checkIn;
        public Instant checkOut;
    }

    @Entity(name = "LeaveRequest")
    @Table(name = "leave_requests")
    public static class LeaveRequest {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;
        @ManyToOne(optional = false)
        public Employee employee;
        @Column(nullable = false)
        public LocalDate fromDate;
        @Column(nullable = false)
        public LocalDate toDate;
        @Column(nullable = false, length = 500)
        public String reason;
        @Enumerated(EnumType.STRING)
        @Column(nullable = false)
        public LeaveStatus status = LeaveStatus.PENDING;
        public String decidedBy;
        @Version
        public long version; // stops two people deciding the same request
    }

    @Entity(name = "SalaryHistory")
    @Table(name = "salary_history")
    public static class SalaryHistory {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;
        @ManyToOne(optional = false)
        public Employee employee;
        @Column(precision = 12, scale = 2)
        public BigDecimal oldSalary;
        @Column(precision = 12, scale = 2)
        public BigDecimal newSalary;
        public String changedBy;
        public Instant changedAt = Instant.now();
    }

    @Entity(name = "AuditLog")
    @Table(name = "audit_logs")
    public static class AuditLog {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;
        public String actor;
        public String action;
        @Column(length = 500)
        public String details;
        public Instant createdAt = Instant.now();
    }
}
