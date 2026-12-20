package com.leaveflow.service;

import com.leaveflow.domain.*;
import com.leaveflow.repository.LeaveBalanceRepository;
import com.leaveflow.repository.LeaveRequestRepository;
import com.leaveflow.repository.LeaveTypeRepository;
import com.leaveflow.repository.DepartmentRepository;
import com.leaveflow.repository.UserRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class DataSeeder {
    private final UserRepository users;
    private final DepartmentRepository departments;
    private final LeaveTypeRepository types;
    private final LeaveBalanceRepository balances;
    private final LeaveRequestRepository requests;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    public DataSeeder(UserRepository users, DepartmentRepository departments, LeaveTypeRepository types,
                      LeaveBalanceRepository balances,
                      LeaveRequestRepository requests, PasswordEncoder passwordEncoder,
                      JdbcTemplate jdbcTemplate) {
        this.users = users;
        this.departments = departments;
        this.types = types;
        this.balances = balances;
        this.requests = requests;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void seed() {
        String demoPassword = passwordEncoder.encode("LeaveFlow123!");
        migrateLegacyDepartments();
        Department administration = ensureDepartment("Administration");
        Department it = ensureDepartment("IT Department");
        Department hr = ensureDepartment("Human Resources");

        users.findByEmailIgnoreCase("superadmin@leaveflow.local").orElseGet(() ->
                users.save(new User("Super", "Admin", "superadmin@leaveflow.local", demoPassword,
                        Role.ADMIN, administration, null)));

        users.findByEmailIgnoreCase("admin@leaveflow.local").orElseGet(() ->
                users.save(new User("Alice", "Administrator", "admin@leaveflow.local", demoPassword,
                        Role.ADMIN, administration, null)));

        User itManager = users.findByEmailIgnoreCase("manager@leaveflow.local").orElseGet(() ->
                users.save(new User("Maria", "Garcia", "manager@leaveflow.local", demoPassword,
                        Role.MANAGER, it, null)));
        User hrManager = users.findByEmailIgnoreCase("hrmanager@leaveflow.local").orElseGet(() ->
                users.save(new User("Robert", "Smith", "hrmanager@leaveflow.local", demoPassword,
                        Role.MANAGER, hr, null)));

        User john = ensureUser("John", "Doe", "employee@leaveflow.local", demoPassword, it, itManager);
        User anna = ensureUser("Anna", "Reyes", "anna@leaveflow.local", demoPassword, it, itManager);
        User mark = ensureUser("Mark", "Santos", "mark@leaveflow.local", demoPassword, it, itManager);
        User lisa = ensureUser("Lisa", "Cruz", "lisa@leaveflow.local", demoPassword, hr, hrManager);
        User peter = ensureUser("Peter", "Garcia", "peter@leaveflow.local", demoPassword, hr, hrManager);

        LeaveType vacation = ensureType("Vacation Leave", true);
        LeaveType sick = ensureType("Sick Leave", true);
        LeaveType emergency = ensureType("Emergency Leave", true);
        ensureType("Unpaid Leave", false);

        for (User user : List.of(itManager, hrManager, john, anna, mark, lisa, peter)) {
            ensureBalance(user, vacation, "15.00", "6.50");
            ensureBalance(user, sick, "12.00", "2.00");
            ensureBalance(user, emergency, "5.00", "1.00");
        }

        if (requests.count() == 0) {
            requests.save(new LeaveRequest(john, vacation, LocalDate.of(2027, 1, 11),
                    LocalDate.of(2027, 1, 13), new BigDecimal("3.00"), "Family vacation"));
            requests.save(new LeaveRequest(anna, sick, LocalDate.of(2027, 1, 8),
                    LocalDate.of(2027, 1, 8), new BigDecimal("1.00"), "Medical appointment"));
            requests.save(new LeaveRequest(mark, emergency, LocalDate.of(2027, 1, 14),
                    LocalDate.of(2027, 1, 15), new BigDecimal("2.00"), "Urgent family matter"));
            requests.save(new LeaveRequest(lisa, vacation, LocalDate.of(2027, 1, 18),
                    LocalDate.of(2027, 1, 19), new BigDecimal("2.00"), "Personal travel"));

            LeaveRequest approvedJohn = new LeaveRequest(john, vacation, LocalDate.of(2026, 11, 16),
                    LocalDate.of(2026, 11, 17), new BigDecimal("2.00"), "Personal trip");
            approvedJohn.review(itManager, LeaveStatus.APPROVED, "Approved. Enjoy your time off.");
            requests.save(approvedJohn);

            LeaveRequest rejectedMark = new LeaveRequest(mark, sick, LocalDate.of(2026, 11, 10),
                    LocalDate.of(2026, 11, 10), new BigDecimal("1.00"), "Medical appointment");
            rejectedMark.review(itManager, LeaveStatus.REJECTED, "Please coordinate alternate coverage dates.");
            requests.save(rejectedMark);
        }
    }

    private User ensureUser(String first, String last, String email, String passwordHash,
                            Department department, User manager) {
        return users.findByEmailIgnoreCase(email).orElseGet(() ->
                users.save(new User(first, last, email, passwordHash, Role.EMPLOYEE, department, manager)));
    }

    private Department ensureDepartment(String name) {
        return departments.findByNameIgnoreCase(name)
                .orElseGet(() -> departments.save(new Department(name)));
    }

    private void migrateLegacyDepartments() {
        Boolean legacyColumnExists = jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_schema = current_schema()
                      AND table_name = 'users'
                      AND column_name = 'department'
                )
                """, Boolean.class);
        if (!Boolean.TRUE.equals(legacyColumnExists)) {
            return;
        }

        jdbcTemplate.update("""
                INSERT INTO departments (name)
                SELECT DISTINCT ON (lower(trim(u.department))) trim(u.department)
                FROM users u
                WHERE u.department_id IS NULL
                  AND u.department IS NOT NULL
                  AND trim(u.department) <> ''
                  AND NOT EXISTS (
                      SELECT 1 FROM departments d
                      WHERE lower(d.name) = lower(trim(u.department))
                  )
                ORDER BY lower(trim(u.department)), trim(u.department)
                ON CONFLICT (name) DO NOTHING
                """);
        jdbcTemplate.update("""
                UPDATE users u
                SET department_id = d.id
                FROM departments d
                WHERE u.department_id IS NULL
                  AND u.department IS NOT NULL
                  AND lower(d.name) = lower(trim(u.department))
                """);
        jdbcTemplate.execute("ALTER TABLE users DROP COLUMN department");
    }

    private LeaveType ensureType(String name, boolean paid) {
        return types.findByNameIgnoreCase(name).orElseGet(() -> types.save(new LeaveType(name, paid)));
    }

    private void ensureBalance(User user, LeaveType type, String allocated, String used) {
        if (balances.findByUserIdAndLeaveTypeId(user.getId(), type.getId()).isEmpty()) {
            balances.save(new LeaveBalance(user, type, new BigDecimal(allocated), new BigDecimal(used)));
        }
    }
}
