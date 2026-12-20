package com.leaveflow.service;

import com.leaveflow.domain.Department;
import com.leaveflow.domain.LeaveBalance;
import com.leaveflow.domain.LeaveType;
import com.leaveflow.domain.Role;
import com.leaveflow.domain.User;
import com.leaveflow.dto.ApiDtos.CreateUserRequest;
import com.leaveflow.dto.ApiDtos.CreateDepartmentRequest;
import com.leaveflow.dto.ApiDtos.UpdateUserRequest;
import com.leaveflow.repository.DepartmentRepository;
import com.leaveflow.repository.LeaveBalanceRepository;
import com.leaveflow.repository.LeaveRequestRepository;
import com.leaveflow.repository.LeaveTypeRepository;
import com.leaveflow.repository.UserRepository;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.server.ResponseStatusException;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {
    @Mock private DepartmentRepository departmentRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private LeaveRequestRepository leaveRequestRepository;
    @Mock private LeaveTypeRepository leaveTypeRepository;
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private AdminUserService service;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(departmentRepository, leaveBalanceRepository, leaveRequestRepository,
                leaveTypeRepository, userRepository, passwordEncoder);
    }

    @Test
    void createUserUsesSelectedDepartmentAndEncodesPassword() {
        Department department = new Department("Engineering");
        when(departmentRepository.findById(7L)).thenReturn(Optional.of(department));
        when(userRepository.findByEmailIgnoreCase("sam@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("ChangeMe123!")).thenReturn("encoded-password");
        stubDefaultLeaveTypes();
        doAnswer(invocation -> invocation.getArgument(0))
                .when(userRepository).save(ArgumentMatchers.any(User.class));

        var result = service.createUser(new CreateUserRequest(" Sam ", "Lee", "sam@example.com",
                Role.EMPLOYEE, 7L, null, "ChangeMe123!"));

        assertEquals("Engineering", result.department());
        assertEquals("Sam", result.firstName());
        verify(userRepository).save(ArgumentMatchers.argThat(user ->
                user.getDepartmentEntity() == department
                        && user.getPasswordHash().equals("encoded-password")));
        verify(leaveBalanceRepository).saveAll(
                ArgumentMatchers.<Iterable<LeaveBalance>>argThat(this::hasDefaultLeaveBalances));
    }

    @Test
    void createUserRejectsManagerAssignmentForAdminRole() {
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.empty());
        when(departmentRepository.findById(7L)).thenReturn(Optional.of(new Department("Engineering")));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.createUser(new CreateUserRequest("Sam", "Lee", "admin@example.com",
                        Role.ADMIN, 7L, 3L, "ChangeMe123!")));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void createManagerCanBeAssignedAnActiveManager() {
        Department department = new Department("Engineering");
        User manager = new User("Taylor", "Lead", "lead@example.com", "encoded",
                Role.MANAGER, department, null);
        when(departmentRepository.findById(7L)).thenReturn(Optional.of(department));
        when(userRepository.findByEmailIgnoreCase("sam@example.com")).thenReturn(Optional.empty());
        when(userRepository.findById(3L)).thenReturn(Optional.of(manager));
        when(passwordEncoder.encode("ChangeMe123!")).thenReturn("encoded-password");
        stubDefaultLeaveTypes();
        doAnswer(invocation -> invocation.getArgument(0))
                .when(userRepository).save(ArgumentMatchers.any(User.class));

        var result = service.createUser(new CreateUserRequest("Sam", "Lee", "sam@example.com",
                Role.MANAGER, 7L, 3L, "ChangeMe123!"));

        assertEquals("Taylor Lead", result.managerName());
        verify(userRepository).save(ArgumentMatchers.argThat(user -> user.getManager() == manager));
        verify(leaveBalanceRepository).saveAll(
                ArgumentMatchers.<Iterable<LeaveBalance>>argThat(this::hasDefaultLeaveBalances));
    }

    @Test
    void createAdminDoesNotInitializeEmployeeLeaveBalances() {
        Department department = new Department("Administration");
        when(departmentRepository.findById(7L)).thenReturn(Optional.of(department));
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("ChangeMe123!")).thenReturn("encoded-password");
        doAnswer(invocation -> invocation.getArgument(0))
                .when(userRepository).save(ArgumentMatchers.any(User.class));

        service.createUser(new CreateUserRequest("Admin", "User", "admin@example.com",
                Role.ADMIN, 7L, null, "ChangeMe123!"));

        org.mockito.Mockito.verifyNoInteractions(leaveBalanceRepository, leaveTypeRepository);
    }

    @Test
    void deactivateUserRemovesItsRequestsAndBalancesBeforeDeactivation() {
        User user = mock(User.class);
        when(user.isActive()).thenReturn(true);
        when(userRepository.findById(12L)).thenReturn(Optional.of(user));

        service.deactivateUser(7L, 12L);

        verify(leaveRequestRepository).deleteByEmployeeId(12L);
        verify(leaveBalanceRepository).deleteByUserId(12L);
        verify(user).setActive(false);
    }

    @Test
    void updateUserCannotChangeAnAdministratorRole() {
        User administrator = mock(User.class);
        when(administrator.getRole()).thenReturn(Role.ADMIN);
        when(userRepository.findById(12L)).thenReturn(Optional.of(administrator));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.updateUser(12L, new UpdateUserRequest("Admin", "User",
                        "admin@example.com", Role.EMPLOYEE, 7L, null, null)));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void updateUserCannotPromoteManagerToAdministrator() {
        User manager = mock(User.class);
        when(manager.getRole()).thenReturn(Role.MANAGER);
        when(userRepository.findById(12L)).thenReturn(Optional.of(manager));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.updateUser(12L, new UpdateUserRequest("Manager", "User",
                        "manager@example.com", Role.ADMIN, 7L, null, null)));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void updateDepartmentRenamesAndReturnsTheDepartment() {
        Department department = mock(Department.class);
        when(department.getId()).thenReturn(7L);
        when(department.getName()).thenReturn("People");
        when(departmentRepository.findById(7L)).thenReturn(Optional.of(department));
        when(departmentRepository.existsByNameIgnoreCaseAndIdNot("People", 7L)).thenReturn(false);

        var result = service.updateDepartment(7L, new CreateDepartmentRequest("People"));

        assertEquals(7L, result.id());
        assertEquals("People", result.name());
        verify(department).rename("People");
    }

    @Test
    void deleteDepartmentRejectsDepartmentsWithAssignedUsers() {
        Department department = mock(Department.class);
        when(departmentRepository.findById(7L)).thenReturn(Optional.of(department));
        when(userRepository.existsByDepartment_Id(7L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.deleteDepartment(7L));

        assertEquals(409, exception.getStatusCode().value());
        verify(departmentRepository, never()).delete(department);
    }

    @Test
    void deactivateUserRejectsTheAuthenticatedAdmin() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.deactivateUser(7L, 7L));

        assertEquals(400, exception.getStatusCode().value());
        verifyNoInteractions(userRepository, leaveRequestRepository, leaveBalanceRepository);
    }

    @Test
    void getAdminUsersReturnsTheRequestedSearchPageInStableOrder() {
        Pageable sortedPage = PageRequest.of(1, 10, Sort.by(
                Sort.Order.asc("lastName"), Sort.Order.asc("firstName"), Sort.Order.asc("id")));
        when(userRepository.findAll(
                ArgumentMatchers.<Specification<User>>any(), ArgumentMatchers.eq(sortedPage)))
                .thenReturn(Page.empty(sortedPage));

        var result = service.getAdminUsers("admin", PageRequest.of(1, 10));

        assertEquals(1, result.page());
        assertEquals(10, result.size());
        verify(userRepository).findAll(
                ArgumentMatchers.<Specification<User>>any(), ArgumentMatchers.eq(sortedPage));
    }

    private void stubDefaultLeaveTypes() {
        when(leaveTypeRepository.findByNameIgnoreCase("Emergency Leave"))
                .thenReturn(Optional.of(new LeaveType("Emergency Leave", true)));
        when(leaveTypeRepository.findByNameIgnoreCase("Sick Leave"))
                .thenReturn(Optional.of(new LeaveType("Sick Leave", true)));
        when(leaveTypeRepository.findByNameIgnoreCase("Vacation Leave"))
                .thenReturn(Optional.of(new LeaveType("Vacation Leave", true)));
    }

    private boolean hasDefaultLeaveBalances(Iterable<LeaveBalance> balances) {
        Map<String, BigDecimal> allocatedDays = new HashMap<>();
        for (LeaveBalance balance : balances) {
            if (balance.getUsedDays().compareTo(BigDecimal.ZERO) != 0) return false;
            allocatedDays.put(balance.getLeaveType().getName(), balance.getAllocatedDays());
        }
        return allocatedDays.equals(Map.of(
                "Emergency Leave", new BigDecimal("4.00"),
                "Sick Leave", new BigDecimal("10.00"),
                "Vacation Leave", new BigDecimal("10.00")));
    }
}
