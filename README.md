# LeaveFlow Backend API

Standalone Spring Boot REST API for the LeaveFlow Leave Management System. It uses PostgreSQL, JWT authentication, and three roles: `EMPLOYEE`, `MANAGER`, and `ADMIN`.

## Requirements

- Java 21+
- Maven 3.9+
- PostgreSQL 14+

## Run locally

1. Create a database:

   ```sql
   CREATE DATABASE leaveflow;
   ```

2. Copy `.env.example` to `.env` and update the PostgreSQL credentials and JWT secret.

   Spring Boot imports `.env` as Java properties using `spring.config.import`; environment variables supplied by Render override local values.

3. Start the API from this folder:

   ```bash
   mvn spring-boot:run
   ```

4. Verify the health endpoint:

   ```text
   http://localhost:8080/api/health
   ```

   Browse and try the API at [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html). Use **Authorize** to enter a JWT bearer token for protected endpoints.

The first startup creates the JPA schema and inserts demo accounts, leave types, balances, and a few sample requests. `DDL_AUTO=update` is convenient for local development. Before production use, introduce versioned database migrations and set `DDL_AUTO=validate`.

The query indexes are declared in the JPA entities and are created automatically when Hibernate runs with `DDL_AUTO=update`. On an existing production database using `DDL_AUTO=validate`, apply `src/main/resources/db/department-schema-migration.sql` and `src/main/resources/db/performance-indexes.sql` before deployment. Both scripts are safe to re-run. The department migration backfills existing text department values into the new relation and drops the old `users.department` column. The performance script's concurrent index builds must be executed outside a transaction (for example, through `psql`).

## Demo accounts

All demo accounts use this password: `LeaveFlow123!`

| Role | Email | Scope |
|---|---|---|
| Admin | `superadmin@leaveflow.local` | Default super administrator |
| Admin | `admin@leaveflow.local` | Company-wide administration and oversight |
| Manager | `manager@leaveflow.local` | IT Department team only |
| Manager | `hrmanager@leaveflow.local` | Human Resources team only |
| Employee | `employee@leaveflow.local` | John Doe; reports to Maria Garcia |
| Employee | `anna@leaveflow.local` | Anna Reyes; reports to Maria Garcia |
| Employee | `mark@leaveflow.local` | Mark Santos; reports to Maria Garcia |
| Employee | `lisa@leaveflow.local` | Lisa Cruz; reports to Robert Smith |
| Employee | `peter@leaveflow.local` | Peter Garcia; reports to Robert Smith |

**Demo credentials must be replaced or disabled before production.** The seeded password is intentionally identical for easy local evaluation.

## Main API routes

### Authentication

- `POST /api/auth/login`
- `GET /api/auth/me`
- `PUT /api/auth/password` (Employees and Managers; requires current password)

Password changes require a valid bearer token. Send `currentPassword` and `newPassword` as JSON; the new password must be 8–72 characters. This endpoint is available to employees and managers, not administrators.

```json
{
  "currentPassword": "CurrentPassword123!",
  "newPassword": "NewPassword123!"
}
```

### Employee

- `GET /api/leave/types`
- `GET /api/leave/balances`
- `POST /api/leave/requests`
- `GET /api/leave/requests/me`
- `PUT /api/leave/requests/{id}/cancel`

### Manager

- `GET /api/manager/departments`
- `GET /api/manager/team`
- `GET /api/manager/requests`
- `PUT /api/manager/requests/{id}/approve`
- `PUT /api/manager/requests/{id}/reject`

A manager can review only requests from users whose `manager_id` points to the authenticated manager. The ownership check is performed in the service layer on every review action, not only in the UI.

### Administrator

- `GET /api/admin/summary`
- `GET /api/admin/employees`
- `GET /api/admin/admin-users`
- `POST /api/admin/employees`
- `PUT /api/admin/employees/{id}`
- `DELETE /api/admin/employees/{id}`
- `GET /api/admin/departments`
- `POST /api/admin/departments`
- `PUT /api/admin/departments/{id}`
- `PATCH /api/admin/departments/{id}`
- `DELETE /api/admin/departments/{id}`
- `GET /api/admin/requests`
- `PUT /api/admin/requests/{id}/approve`
- `PUT /api/admin/requests/{id}/reject`

Administrator review endpoints are intended for exception handling and oversight.
Departments are stored separately and users reference them by `departmentId`. Fetch departments for user forms with `GET /api/admin/departments`; create additional options with `POST /api/admin/departments`. Existing text department values are linked to department records and the old `users.department` column is dropped during startup.
The manager department list is available through `GET /api/manager/departments`. Admin accounts are listed separately through the paginated, searchable `GET /api/admin/admin-users` endpoint. Deleting a user deactivates the account and removes that user's leave balances and submitted leave requests; an administrator cannot deactivate their own account.
Departments can be created, renamed, and deleted by administrators. Deletion returns a conflict while any user remains assigned to the department. Employee and manager accounts cannot be promoted to administrator; create a separate administrator account instead.

Rename a department with `PUT` or `PATCH /api/admin/departments/{id}` and a JSON body such as `{"name":"People"}`. Deletion is rejected while any user is assigned to that department.

Create a user with `POST /api/admin/employees`:

```json
{
  "firstName": "Sam",
  "lastName": "Lee",
  "email": "sam.lee@example.com",
  "role": "EMPLOYEE",
  "departmentId": 2,
  "managerId": 3,
  "password": "ChangeMe123!"
}
```

Update a user with `PUT /api/admin/employees/{id}` using the same profile fields. The `password` field is optional on updates; omit it to keep the current password. An administrator account cannot be changed to another role, and an employee or manager cannot be promoted to administrator.
Creating an employee or manager also initializes leave balances: 4 Emergency Leave days, 10 Sick Leave days, and 10 Vacation Leave days. New administrators do not receive these employee leave balances.

### Pagination, search, and filters

Collection endpoints return a page object with `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`. Page numbers are zero-based, the default page size is 20, and the maximum is 100. For example:

```text
GET /api/admin/requests?page=0&size=20&status=PENDING&search=garcia&fromDate=2027-01-01&toDate=2027-03-31
```

Request lists (`/api/leave/requests/me`, `/api/manager/requests`, `/api/admin/requests`) support `status`, `leaveTypeId`, `fromDate`, `toDate`, and `search`; manager and admin request lists also support `department`. Date filters include requests overlapping the selected date range. Employee and team lists support `search` and `department`; the admin employee list also supports `role`. Leave types and balances support `search` and the `paid` filter. Filters are optional and can be combined. They are composed only when supplied, avoiding PostgreSQL type-inference problems with null filter parameters. Results have a stable server-defined order; arbitrary client sorting is not accepted.

Paginating collection responses changes their former bare-array shape. Consumers should read array items from the page object's `content` field.

Requests to unknown routes return 404 with a generic resource-not-found response. Confirm the URL and HTTP method if a frontend call returns this response. Unexpected API errors are logged with server-side details; responses expose a generic error message rather than internal exception details.

## Request examples

Login:

```json
{
  "email": "employee@leaveflow.local",
  "password": "LeaveFlow123!"
}
```

Create a leave request (use the leave type ID returned by `/api/leave/types`):

```json
{
  "leaveTypeId": 1,
  "startDate": "2027-01-11",
  "endDate": "2027-01-13",
  "halfDay": false,
  "reason": "Family vacation"
}
```

Approve:

```json
{
  "comment": "Approved. Please coordinate handover before your leave."
}
```

Reject (comment is required):

```json
{
  "comment": "Please select dates that do not overlap with the release window."
}
```

## Configuration

| Variable | Purpose | Local default |
|---|---|---|
| `DB_URL` | JDBC connection URL | `jdbc:postgresql://localhost:5432/leaveflow` |
| `DB_USERNAME` | Database username | `postgres` |
| `DB_PASSWORD` | Database password | `postgres` |
| `JWT_SECRET` | HS256 signing secret; minimum 32 bytes | Development-only value in `application.yml` |
| `JWT_EXPIRATION_HOURS` | Token lifetime | `8` |
| `APP_TIME_ZONE` | Business date calculations | `Asia/Manila` |
| `CORS_ALLOWED_ORIGINS` | Comma-separated frontend origins | `http://localhost:5173` |
| `DDL_AUTO` | Hibernate schema mode | `update` |
| `PORT` | HTTP port | `8080` |

For Render + Neon, provide the Neon JDBC URL and credentials as Render environment variables. Do not commit `.env` or production secrets.

## Render deployment

1. Push this backend folder to its own GitHub repository.
2. In Render, create a **New Web Service** and connect the backend repository.
3. Select **Docker** as the runtime. Render documents Docker as the supported route for JVM-based applications.
4. Keep the Dockerfile path as `./Dockerfile`.
5. Add `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, and `DDL_AUTO` in the Render environment settings.
6. Set `CORS_ALLOWED_ORIGINS` to the exact Vercel frontend origin when the frontend is deployed (no trailing slash).
7. Use `DDL_AUTO=update` only for an initial demo. Plan schema migrations and `validate` before handling real employee data.

The Dockerfile listens on port 8080 and honors Render's injected `PORT` value through Spring Boot configuration.

## Current scope and production notes

- Leave duration counts weekdays (Monday-Friday); public holidays are not yet excluded. Add a company holiday calendar before applying this to actual leave entitlements.
- Paid leave balances are checked when submitted and checked again when approved. Credits are deducted only on approval.
- Pending requests do not deduct credits. Rejected/cancelled requests do not deduct credits.
- Supporting document upload is intentionally not included, per the current LeaveFlow scope.
- This is a portfolio/MVP foundation. Add database migrations, password reset, account provisioning, notification delivery, audit-event persistence, rate limiting, and stronger operational monitoring before production use.
