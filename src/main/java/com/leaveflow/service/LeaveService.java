package com.leaveflow.service;

import com.leaveflow.domain.*;
import com.leaveflow.dto.ApiDtos.*;
import com.leaveflow.repository.LeaveBalanceRepository;
import com.leaveflow.repository.LeaveRequestRepository;
import com.leaveflow.repository.LeaveTypeRepository;
import com.leaveflow.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Predicate;


import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.ArrayList;

@Service
public class LeaveService {
    private static final List<LeaveStatus> ACTIVE_REQUEST_STATUSES = List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final UserRepository userRepository;
    private final ZoneId businessZone;

    public LeaveService(LeaveTypeRepository leaveTypeRepository,
                        LeaveBalanceRepository leaveBalanceRepository,
                        LeaveRequestRepository leaveRequestRepository,
                        UserRepository userRepository,
                        @Value("${app.business-time-zone:Asia/Manila}") String businessTimeZone) {
        this.leaveTypeRepository = leaveTypeRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.userRepository = userRepository;
        this.businessZone = ZoneId.of(businessTimeZone);
    }

    @Transactional(readOnly = true)
    public PageDto<LeaveTypeDto> getLeaveTypes(String search, Boolean paid, Pageable pageable) {
        String normalizedSearch = normalize(search);
        Specification<LeaveType> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            if (normalizedSearch != null) {
                predicates.add(cb.like(cb.lower(root.get("name")), likePattern(normalizedSearch)));
            }
            if (paid != null) {
                predicates.add(cb.equal(root.get("paid"), paid));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Pageable sorted = withSort(pageable, Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id")));
        return PageDto.from(leaveTypeRepository.findAll(specification, sorted)
                .map(type -> new LeaveTypeDto(type.getId(), type.getName(), type.isPaid())));
    }

    @Transactional(readOnly = true)
    public PageDto<LeaveBalanceDto> getBalances(User employee, String search, Boolean paid, Pageable pageable) {
        String normalizedSearch = normalize(search);
        Specification<LeaveBalance> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), employee.getId()));
            if (normalizedSearch != null) {
                predicates.add(cb.like(cb.lower(root.get("leaveType").get("name")), likePattern(normalizedSearch)));
            }
            if (paid != null) {
                predicates.add(cb.equal(root.get("leaveType").get("paid"), paid));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Pageable sorted = withSort(pageable, Sort.by(
                Sort.Order.asc("leaveType.name"), Sort.Order.asc("id")));
        return PageDto.from(leaveBalanceRepository.findAll(specification, sorted)
                .map(balance -> new LeaveBalanceDto(balance.getLeaveType().getId(), balance.getLeaveType().getName(),
                        balance.getLeaveType().isPaid(), balance.getAllocatedDays(), balance.getUsedDays(),
                        balance.getAvailableDays())));
    }

    @Transactional(readOnly = true)
    public PageDto<LeaveRequestDto> getMyRequests(User employee, LeaveStatus status, Long leaveTypeId,
                                                  LocalDate fromDate, LocalDate toDate, String search,
                                                  Pageable pageable) {
        validateDateRange(fromDate, toDate);
        return searchRequests(employee.getId(), null, status, leaveTypeId, null, fromDate, toDate, search, pageable);
    }

    @Transactional(readOnly = true)
    public PageDto<LeaveRequestDto> getManagerRequests(User manager, LeaveStatus status, Long leaveTypeId,
                                                       String department,
                                                       LocalDate fromDate, LocalDate toDate, String search,
                                                       Pageable pageable) {
        validateDateRange(fromDate, toDate);
        return searchRequests(null, manager.getId(), status, leaveTypeId, department,
                fromDate, toDate, search, pageable);
    }

    @Transactional(readOnly = true)
    public PageDto<LeaveRequestDto> getAllRequests(LeaveStatus status, Long leaveTypeId, String department,
                                                   LocalDate fromDate, LocalDate toDate, String search,
                                                   Pageable pageable) {
        validateDateRange(fromDate, toDate);
        return searchRequests(null, null, status, leaveTypeId, department,
                fromDate, toDate, search, pageable);
    }

    @Transactional(readOnly = true)
    public PageDto<EmployeeDto> getTeam(User manager, String search, String department, Pageable pageable) {
        String normalizedSearch = normalize(search);
        String normalizedDepartment = normalize(department);
        Specification<User> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            predicates.add(cb.equal(root.get("manager").get("id"), manager.getId()));
            if (normalizedDepartment != null) {
                predicates.add(cb.equal(cb.lower(root.get("department").get("name")), normalizedDepartment));
            }
            if (normalizedSearch != null) {
                String pattern = likePattern(normalizedSearch);
                var fullName = cb.lower(cb.concat(cb.concat(root.get("firstName"), " "), root.get("lastName")));
                predicates.add(cb.or(
                        cb.like(fullName, pattern),
                        cb.like(cb.lower(root.get("email")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Pageable sorted = withSort(pageable, Sort.by(
                Sort.Order.asc("lastName"), Sort.Order.asc("firstName"), Sort.Order.asc("id")));
        return PageDto.from(userRepository.findAll(specification, sorted).map(this::toEmployeeDto));
    }

    @Transactional(readOnly = true)
    public PageDto<EmployeeDto> getAllEmployees(Role role, String department, String search, Pageable pageable) {
        String normalizedSearch = normalize(search);
        String normalizedDepartment = normalize(department);
        Specification<User> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            predicates.add(cb.notEqual(root.get("role"), Role.ADMIN));
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (normalizedDepartment != null) {
                predicates.add(cb.equal(cb.lower(root.get("department").get("name")), normalizedDepartment));
            }
            if (normalizedSearch != null) {
                String pattern = likePattern(normalizedSearch);
                var fullName = cb.lower(cb.concat(cb.concat(root.get("firstName"), " "), root.get("lastName")));
                predicates.add(cb.or(
                        cb.like(fullName, pattern),
                        cb.like(cb.lower(root.get("email")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Pageable sorted = withSort(pageable, Sort.by(
                Sort.Order.asc("lastName"), Sort.Order.asc("firstName"), Sort.Order.asc("id")));
        return PageDto.from(userRepository.findAll(specification, sorted).map(this::toEmployeeDto));
    }

    @Transactional(readOnly = true)
    public AdminSummaryDto getAdminSummary() {
        UserRepository.AdminSummaryProjection summary = userRepository.getAdminSummary();
        return new AdminSummaryDto(summary.getEmployees(), summary.getManagers(), summary.getPending(),
                summary.getApproved(), summary.getRejected());
    }

    private PageDto<LeaveRequestDto> searchRequests(Long employeeId, Long managerId, LeaveStatus status,
                                                    Long leaveTypeId, String department,
                                                    LocalDate fromDate, LocalDate toDate,
                                                    String search, Pageable pageable) {
        String normalizedDepartment = normalize(department);
        String normalizedSearch = normalize(search);
        Specification<LeaveRequest> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (employeeId != null) {
                predicates.add(cb.equal(root.get("employee").get("id"), employeeId));
            }
            if (managerId != null) {
                predicates.add(cb.equal(root.get("employee").get("manager").get("id"), managerId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (leaveTypeId != null) {
                predicates.add(cb.equal(root.get("leaveType").get("id"), leaveTypeId));
            }
            if (normalizedDepartment != null) {
                predicates.add(cb.equal(cb.lower(root.get("employee").get("department").get("name")), normalizedDepartment));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("endDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("startDate"), toDate));
            }
            if (normalizedSearch != null) {
                String pattern = likePattern(normalizedSearch);
                var employeeName = cb.lower(cb.concat(
                        cb.concat(root.get("employee").get("firstName"), " "),
                        root.get("employee").get("lastName")));
                predicates.add(cb.or(
                        cb.like(employeeName, pattern),
                        cb.like(cb.lower(root.get("employee").get("email")), pattern),
                        cb.like(cb.lower(root.get("reason")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Pageable sorted = withSort(pageable, Sort.by(
                Sort.Order.desc("submittedAt"), Sort.Order.desc("id")));
        Page<LeaveRequest> result = leaveRequestRepository.findAll(specification, sorted);
        return PageDto.from(result.map(this::toDto));
    }

    @Transactional
    public LeaveRequestDto createRequest(User employee, CreateLeaveRequest input) {
        employee = userRepository.findByIdForUpdate(employee.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User account is no longer available."));
        if (!employee.isActive()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User account is no longer available.");
        }

        if (input.endDate().isBefore(input.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date must be on or after the start date.");
        }
        if (input.halfDay() && !input.startDate().equals(input.endDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A half-day request must use the same start and end date.");
        }

        LeaveType leaveType = leaveTypeRepository.findById(input.leaveTypeId())
                .filter(LeaveType::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected leave type is not available."));

        if (input.startDate().isBefore(LocalDate.now(businessZone))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Leave requests must start today or on a future date.");
        }
        if (input.halfDay() && (input.startDate().getDayOfWeek() == DayOfWeek.SATURDAY
                || input.startDate().getDayOfWeek() == DayOfWeek.SUNDAY)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Half-day leave must be on a working day.");
        }

        BigDecimal duration = input.halfDay()
                ? new BigDecimal("0.50")
                : BigDecimal.valueOf(countWeekdays(input.startDate(), input.endDate()));
        if (duration.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected dates contain no working days.");
        }

        if (leaveRequestRepository.countOverlappingRequests(employee.getId(), ACTIVE_REQUEST_STATUSES,
                input.endDate(), input.startDate()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have a pending or approved leave request that overlaps these dates.");
        }

        if (leaveType.isPaid()) {
            LeaveBalance balance = leaveBalanceRepository.findByUserIdAndLeaveTypeIdForUpdate(employee.getId(), leaveType.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "No leave balance is configured for this leave type. Contact HR."));
            if (balance.getAvailableDays().compareTo(duration) < 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Insufficient leave balance. Available: " + balance.getAvailableDays() + " day(s).");
            }
        }

        LeaveRequest saved = leaveRequestRepository.save(new LeaveRequest(employee, leaveType,
                input.startDate(), input.endDate(), duration, input.reason().trim()));
        return toDto(saved);
    }

    @Transactional
    public LeaveRequestDto cancelMyRequest(User employee, Long requestId) {
        LeaveRequest request = leaveRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found."));
        if (!request.getEmployee().getId().equals(employee.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only cancel your own leave requests.");
        }
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending requests can be cancelled by an employee.");
        }
        request.cancel();
        return toDto(request);
    }

    @Transactional
    public LeaveRequestDto approveAsManager(User manager, Long requestId, String comment) {
        return review(manager, requestId, LeaveStatus.APPROVED, comment, false);
    }

    @Transactional
    public LeaveRequestDto rejectAsManager(User manager, Long requestId, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A comment is required when rejecting a leave request.");
        }
        return review(manager, requestId, LeaveStatus.REJECTED, comment, false);
    }

    @Transactional
    public LeaveRequestDto approveAsAdmin(User admin, Long requestId, String comment) {
        return review(admin, requestId, LeaveStatus.APPROVED, comment, true);
    }

    @Transactional
    public LeaveRequestDto rejectAsAdmin(User admin, Long requestId, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A comment is required when rejecting a leave request.");
        }
        return review(admin, requestId, LeaveStatus.REJECTED, comment, true);
    }

    private LeaveRequestDto review(User reviewer, Long requestId, LeaveStatus decision, String comment, boolean adminOverride) {
        LeaveRequest request = leaveRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found."));
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This request has already been processed.");
        }

        if (adminOverride) {
            if (reviewer.getRole() != Role.ADMIN) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator permission is required.");
            }
        } else {
            if (reviewer.getRole() != Role.MANAGER || request.getEmployee().getManager() == null
                    || !request.getEmployee().getManager().getId().equals(reviewer.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "You are not authorized to review requests from employees outside your assigned team.");
            }
        }

        if (decision == LeaveStatus.APPROVED && request.getLeaveType().isPaid()) {
            LeaveBalance balance = leaveBalanceRepository.findByUserIdAndLeaveTypeIdForUpdate(
                            request.getEmployee().getId(), request.getLeaveType().getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Employee has no configured balance for this leave type."));
            if (balance.getAvailableDays().compareTo(request.getDurationDays()) < 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "The employee no longer has enough leave balance to approve this request.");
            }
            balance.addUsedDays(request.getDurationDays());
            leaveBalanceRepository.save(balance);
        }

        request.review(reviewer, decision, comment == null || comment.isBlank() ? null : comment.trim());
        return toDto(request);
    }

    private long countWeekdays(LocalDate start, LocalDate end) {
        long days = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1;
        long fullWeeks = days / 7;
        long weekdays = fullWeeks * 5;
        for (long offset = 0; offset < days % 7; offset++) {
            DayOfWeek day = start.plusDays(fullWeeks * 7 + offset).getDayOfWeek();
            if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY) weekdays++;
        }
        return weekdays;
    }

    private void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'fromDate' must be on or before 'toDate'.");
        }
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String likePattern(String normalizedValue) {
        String escaped = normalizedValue.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private Pageable withSort(Pageable pageable, Sort sort) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    private LeaveRequestDto toDto(LeaveRequest request) {
        User employee = request.getEmployee();
        return new LeaveRequestDto(request.getId(), employee.getId(), employee.getFullName(), employee.getEmail(),
                employee.getDepartment(), request.getLeaveType().getId(), request.getLeaveType().getName(),
                request.getStartDate(), request.getEndDate(), request.getDurationDays(), request.getReason(),
                request.getStatus().name(), request.getReviewer() == null ? null : request.getReviewer().getFullName(),
                request.getReviewerComment(), request.getSubmittedAt(), request.getReviewedAt());
    }

    private EmployeeDto toEmployeeDto(User user) {
        return new EmployeeDto(user.getId(), user.getFirstName(), user.getLastName(), user.getFullName(),
                user.getEmail(), user.getRole().name(),
                user.getDepartmentEntity() == null ? null : user.getDepartmentEntity().getId(),
                user.getDepartment(),
                user.getManager() == null ? null : user.getManager().getId(),
                user.getManager() == null ? null : user.getManager().getFullName());
    }
}
