# Smart Attendance System

Employee and attendance management. Backend: Java, Spring Boot, PostgreSQL, JWT.
The fingerprint scan is a **simulation**. No biometric data is read or stored.

## Run the backend (Windows Command Prompt)

```bat
cd backend
set "DB_PASSWORD=your-postgres-password"
set "JWT_SECRET=type-any-long-random-text-of-32-or-more-characters"
set "ADMIN_PASSWORD=choose-at-least-8-characters"
mvn spring-boot:run
```

The server runs at http://localhost:8080. Log in as `admin`.
Never write real passwords into files that you commit.

## API

| Method | Path | Who |
|---|---|---|
| POST | /api/auth/login | everyone |
| GET, POST | /api/departments | Admin, HR |
| GET, POST | /api/employees | Admin, HR |
| PUT, DELETE | /api/employees/{id} | Admin, HR |
| POST | /api/employees/{id}/restore | Admin, HR |
| POST | /api/attendance/scan | employees |
| GET | /api/attendance/me?month=2027-01 | employees |
| GET | /api/attendance/report?month=2027-01 | Admin, HR, Manager |
| POST | /api/leaves | employees |
| GET | /api/leaves/me | employees |
| GET | /api/leaves/pending | Admin, HR, Manager |
| POST | /api/leaves/{id}/approve or /reject | Admin, HR, Manager |
| POST | /api/payroll/increment | Admin, HR |
| GET | /api/payroll/me?month=2027-01 | employees |
| GET | /api/payroll/report?month=2027-01 | Admin, HR |
| GET | /api/payroll/history/{employeeId} | Admin, HR |
| GET | /api/audit-logs | Admin |

Send the login token as the header `Authorization: Bearer <token>`.

## Not built yet

React frontend, offline sync, device and ERP simulation, Swagger, Redis, Spring Batch, Docker.
