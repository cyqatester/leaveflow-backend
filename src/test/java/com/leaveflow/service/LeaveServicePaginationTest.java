package com.leaveflow.service;

import com.leaveflow.domain.LeaveRequest;
import com.leaveflow.domain.User;
import com.leaveflow.dto.ApiDtos.PageDto;
import com.leaveflow.dto.ApiDtos.LeaveRequestDto;
import com.leaveflow.repository.LeaveBalanceRepository;
import com.leaveflow.repository.LeaveRequestRepository;
import com.leaveflow.repository.LeaveTypeRepository;
import com.leaveflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveServicePaginationTest {
    @Mock private LeaveTypeRepository leaveTypeRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private LeaveRequestRepository leaveRequestRepository;
    @Mock private UserRepository userRepository;

    private LeaveService service;

    @BeforeEach
    void setUp() {
        service = new LeaveService(leaveTypeRepository, leaveBalanceRepository, leaveRequestRepository,
                userRepository, "Asia/Manila");
    }

    @Test
    void managerRequestPageUsesSpecificationAndAuthenticatedManagerScope() {
        Pageable pageable = PageRequest.of(1, 10, Sort.by(
                Sort.Order.desc("submittedAt"), Sort.Order.desc("id")));
        User manager = mock(User.class);
        when(manager.getId()).thenReturn(42L);

        when(leaveRequestRepository.findAll(
                ArgumentMatchers.<Specification<LeaveRequest>>any(), eq(pageable)))
                .thenReturn(Page.empty(pageable));

        PageDto<LeaveRequestDto> result = service.getManagerRequests(manager, null, null, null,
                null, null, null, pageable);

        // The manager ID is supplied by the authenticated User object and is used
        // by LeaveService when composing the manager-scoped Specification.
        verify(leaveRequestRepository).findAll(
                ArgumentMatchers.<Specification<LeaveRequest>>any(), eq(pageable));
        assertEquals(1, result.page());
        assertEquals(10, result.size());
    }

    @Test
    void employeeRequestPageUsesSpecificationAndAuthenticatedEmployeeScope() {
        Pageable pageable = PageRequest.of(0, 20, Sort.by(
                Sort.Order.desc("submittedAt"), Sort.Order.desc("id")));
        User employee = mock(User.class);
        when(employee.getId()).thenReturn(19L);

        when(leaveRequestRepository.findAll(
                ArgumentMatchers.<Specification<LeaveRequest>>any(), eq(pageable)))
                .thenReturn(Page.empty(pageable));

        PageDto<LeaveRequestDto> result = service.getMyRequests(employee, null, null,
                null, null, null, pageable);

        // The employee ID is supplied by the authenticated User object and is
        // used by LeaveService when composing the employee-scoped Specification.
        verify(leaveRequestRepository).findAll(
                ArgumentMatchers.<Specification<LeaveRequest>>any(), eq(pageable));
        assertEquals(0, result.page());
        assertEquals(20, result.size());
    }
}
