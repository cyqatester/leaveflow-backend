package com.leaveflow.controller;

import com.leaveflow.domain.User;
import com.leaveflow.domain.LeaveStatus;
import com.leaveflow.domain.Role;
import com.leaveflow.dto.ApiDtos.*;
import com.leaveflow.dto.PageQuery;
import com.leaveflow.service.CurrentUserService;
import com.leaveflow.service.AdminUserService;
import com.leaveflow.service.LeaveService;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final LeaveService leaveService;
    private final CurrentUserService currentUserService;
    private final AdminUserService adminUserService;

    public AdminController(LeaveService leaveService, CurrentUserService currentUserService,
                           AdminUserService adminUserService) {
        this.leaveService = leaveService;
        this.currentUserService = currentUserService;
        this.adminUserService = adminUserService;
    }

    @GetMapping("/departments")
    public List<DepartmentDto> departments() {
        return adminUserService.getDepartments();
    }

    @GetMapping("/admin-users")
    public PageDto<EmployeeDto> adminUsers(@RequestParam(required = false) String search,
                                           @ParameterObject @Valid @ModelAttribute PageQuery page) {
        return adminUserService.getAdminUsers(search, page.toPageable());
    }

    @PostMapping("/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentDto createDepartment(@Valid @RequestBody CreateDepartmentRequest request) {
        return adminUserService.createDepartment(request);
    }

    @RequestMapping(path = "/departments/{id}", method = {RequestMethod.PUT, RequestMethod.PATCH})
    public DepartmentDto updateDepartment(@PathVariable Long id,
                                          @Valid @RequestBody CreateDepartmentRequest request) {
        return adminUserService.updateDepartment(id, request);
    }

    @DeleteMapping("/departments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDepartment(@PathVariable Long id) {
        adminUserService.deleteDepartment(id);
    }

    @GetMapping("/requests")
    public PageDto<LeaveRequestDto> requests(@RequestParam(required = false) LeaveStatus status,
                                             @RequestParam(required = false) Long leaveTypeId,
    @RequestParam(required = false) String department,
                                             @RequestParam(required = false) LocalDate fromDate,
                                             @RequestParam(required = false) LocalDate toDate,
                                             @RequestParam(required = false) String search,
                                             @ParameterObject @Valid @ModelAttribute PageQuery page) {
        return leaveService.getAllRequests(status, leaveTypeId, department, fromDate, toDate,
                search, page.toPageable());
    }

    @GetMapping("/employees")
    public PageDto<EmployeeDto> employees(@RequestParam(required = false) Role role,
                                          @RequestParam(required = false) String department,
                                          @RequestParam(required = false) String search,
                                          @ParameterObject @Valid @ModelAttribute PageQuery page) {
        return leaveService.getAllEmployees(role, department, search, page.toPageable());
    }

    @PostMapping("/employees")
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeDto createEmployee(@Valid @RequestBody CreateUserRequest request) {
        return adminUserService.createUser(request);
    }

    @PutMapping("/employees/{id}")
    public EmployeeDto updateEmployee(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
        return adminUserService.updateUser(id, request);
    }

    @DeleteMapping("/employees/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEmployee(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        User admin = currentUserService.fromJwt(jwt);
        adminUserService.deactivateUser(admin.getId(), id);
    }

    @GetMapping("/summary")
    public AdminSummaryDto summary() { return leaveService.getAdminSummary(); }

    @PutMapping("/requests/{id}/approve")
    public LeaveRequestDto approve(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @Valid @RequestBody ReviewRequest request) {
        User admin = currentUserService.fromJwt(jwt);
        return leaveService.approveAsAdmin(admin, id, request.comment());
    }

    @PutMapping("/requests/{id}/reject")
    public LeaveRequestDto reject(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                  @Valid @RequestBody ReviewRequest request) {
        User admin = currentUserService.fromJwt(jwt);
        return leaveService.rejectAsAdmin(admin, id, request.comment());
    }
}
