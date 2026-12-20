package com.leaveflow.service;

import com.leaveflow.domain.Department;
import com.leaveflow.domain.LeaveBalance;
import com.leaveflow.domain.LeaveType;
import com.leaveflow.domain.Role;
import com.leaveflow.domain.User;
import com.leaveflow.dto.ApiDtos.CreateDepartmentRequest;
import com.leaveflow.dto.ApiDtos.CreateUserRequest;
import com.leaveflow.dto.ApiDtos.DepartmentDto;
import com.leaveflow.dto.ApiDtos.EmployeeDto;
import com.leaveflow.dto.ApiDtos.UpdateUserRequest;
import com.leaveflow.dto.ApiDtos.PageDto;
import com.leaveflow.repository.DepartmentRepository;
import com.leaveflow.repository.LeaveBalanceRepository;
import com.leaveflow.repository.LeaveRequestRepository;
import com.leaveflow.repository.LeaveTypeRepository;
import com.leaveflow.repository.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.math.BigDecimal;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import jakarta.persistence.criteria.Predicate;

@Service
public class AdminUserService {
    private final DepartmentRepository departmentRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(DepartmentRepository departmentRepository, LeaveBalanceRepository leaveBalanceRepository,
                            LeaveRequestRepository leaveRequestRepository, LeaveTypeRepository leaveTypeRepository,
                            UserRepository userRepository,
                            PasswordEncoder passwordEncoder) {
        this.departmentRepository = departmentRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<DepartmentDto> getDepartments() {
        return departmentRepository.findAll(Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id")))
                .stream()
                .map(department -> new DepartmentDto(department.getId(), department.getName()))
                .toList();
    }

    @Transactional
    public DepartmentDto createDepartment(CreateDepartmentRequest request) {
        String name = request.name().trim();
        if (departmentRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A department with this name already exists.");
        }
        Department department = departmentRepository.save(new Department(name));
        return new DepartmentDto(department.getId(), department.getName());
    }

    @Transactional
    public DepartmentDto updateDepartment(Long departmentId, CreateDepartmentRequest request) {
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found."));
        String name = request.name().trim();
        if (departmentRepository.existsByNameIgnoreCaseAndIdNot(name, departmentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A department with this name already exists.");
        }
        department.rename(name);
        return new DepartmentDto(department.getId(), department.getName());
    }

    @Transactional
    public void deleteDepartment(Long departmentId) {
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found."));
        if (userRepository.existsByDepartment_Id(departmentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reassign all users before deleting this department.");
        }
        departmentRepository.delete(department);
    }

    @Transactional(readOnly = true)
    public PageDto<EmployeeDto> getAdminUsers(String search, Pageable pageable) {
        String normalizedSearch = search == null || search.isBlank()
                ? null : search.trim().toLowerCase(Locale.ROOT);
        Specification<User> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            predicates.add(cb.equal(root.get("role"), Role.ADMIN));
            if (normalizedSearch != null) {
                String escapedSearch = normalizedSearch.replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_");
                String pattern = "%" + escapedSearch + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.concat(cb.concat(root.get("firstName"), " "), root.get("lastName"))), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Order.asc("lastName"), Sort.Order.asc("firstName"), Sort.Order.asc("id")));
        return PageDto.from(userRepository.findAll(specification, sorted).map(this::toEmployeeDto));
    }

    @Transactional
    public EmployeeDto createUser(CreateUserRequest request) {
        String email = request.email().trim();
        ensureEmailAvailable(email, null);
        Department department = requireDepartment(request.departmentId());
        User manager = resolveManager(request.role(), request.managerId(), null);
        User user = new User(request.firstName().trim(), request.lastName().trim(), email,
                passwordEncoder.encode(request.password()), request.role(), department, manager);
        User createdUser = userRepository.save(user);
        if (request.role() == Role.EMPLOYEE || request.role() == Role.MANAGER) {
            createDefaultLeaveBalances(createdUser);
        }
        return toEmployeeDto(createdUser);
    }

    @Transactional
    public EmployeeDto updateUser(Long userId, UpdateUserRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.getRole() == Role.ADMIN && request.role() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An administrator's role cannot be changed.");
        }
        if (user.getRole() != Role.ADMIN && request.role() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Employee and manager accounts cannot be promoted to administrator.");
        }
        String email = request.email().trim();
        ensureEmailAvailable(email, userId);
        Department department = requireDepartment(request.departmentId());
        User manager = resolveManager(request.role(), request.managerId(), userId);

        user.updateProfile(request.firstName().trim(), request.lastName().trim(), email,
                request.role(), department, manager);
        if (request.password() != null) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        return toEmployeeDto(user);
    }

    @Transactional
    public void deactivateUser(Long actingAdminId, Long userId) {
        if (actingAdminId.equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot delete your own account.");
        }
        User user = userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        leaveRequestRepository.deleteByEmployeeId(userId);
        leaveBalanceRepository.deleteByUserId(userId);
        user.setActive(false);
    }

    private Department requireDepartment(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected department does not exist."));
    }

    private void createDefaultLeaveBalances(User user) {
        LeaveType emergency = requireLeaveType("Emergency Leave");
        LeaveType sick = requireLeaveType("Sick Leave");
        LeaveType vacation = requireLeaveType("Vacation Leave");
        leaveBalanceRepository.saveAll(List.of(
                new LeaveBalance(user, emergency, new BigDecimal("4.00"), BigDecimal.ZERO),
                new LeaveBalance(user, sick, new BigDecimal("10.00"), BigDecimal.ZERO),
                new LeaveBalance(user, vacation, new BigDecimal("10.00"), BigDecimal.ZERO)));
    }

    private LeaveType requireLeaveType(String name) {
        return leaveTypeRepository.findByNameIgnoreCase(name)
                .orElseThrow(() -> new IllegalStateException("Required leave type is not configured: " + name));
    }

    private User resolveManager(Role role, Long managerId, Long userId) {
        if (managerId == null) {
            return null;
        }
        if (role != Role.EMPLOYEE && role != Role.MANAGER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only employees and managers can be assigned a manager.");
        }
        if (managerId.equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A user cannot be their own manager.");
        }
        User manager = userRepository.findById(managerId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected manager is not available."));
        if (manager.getRole() != Role.MANAGER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected user is not a manager.");
        }
        return manager;
    }

    private void ensureEmailAvailable(String email, Long currentUserId) {
        userRepository.findByEmailIgnoreCase(email).ifPresent(existing -> {
            if (!existing.getId().equals(currentUserId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this email already exists.");
            }
        });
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
