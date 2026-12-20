CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_users_manager_active_name
    ON users (manager_id, active, last_name, first_name);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_users_active_role_name
    ON users (active, role, last_name, first_name);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_users_lower_department
    ON users (lower(department));

CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_leave_request_employee_submitted
    ON leave_requests (employee_id, submitted_at, id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_leave_request_status_submitted
    ON leave_requests (status, submitted_at, id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_leave_request_submitted
    ON leave_requests (submitted_at, id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_leave_request_employee_status_dates
    ON leave_requests (employee_id, status, start_date, end_date);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_leave_request_type_submitted
    ON leave_requests (leave_type_id, submitted_at, id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_leave_type_active_name
    ON leave_types (active, name);
