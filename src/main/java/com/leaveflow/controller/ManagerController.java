package com.leaveflow.controller;

import com.leaveflow.domain.User;
import com.leaveflow.domain.LeaveStatus;
import com.leaveflow.dto.ApiDtos.*;
import com.leaveflow.dto.PageQuery;
import com.leaveflow.service.CurrentUserService;
import com.leaveflow.service.AdminUserService;
import com.leaveflow.service.LeaveService;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/manager")
public class ManagerController {
    private final LeaveService leaveService;
    private final CurrentUserService currentUserService;
    private final AdminUserService adminUserService;

    public ManagerController(LeaveService leaveService, CurrentUserService currentUserService,
                             AdminUserService adminUserService) {
        this.leaveService = leaveService;
        this.currentUserService = currentUserService;
        this.adminUserService = adminUserService;
    }

    @GetMapping("/departments")
    public java.util.List<DepartmentDto> departments() {
        return adminUserService.getDepartments();
    }

    @GetMapping("/requests")
    public PageDto<LeaveRequestDto> requests(@AuthenticationPrincipal Jwt jwt,
                                             @RequestParam(required = false) LeaveStatus status,
                                             @RequestParam(required = false) Long leaveTypeId,
                                             @RequestParam(required = false) String department,
                                             @RequestParam(required = false) LocalDate fromDate,
                                             @RequestParam(required = false) LocalDate toDate,
                                             @RequestParam(required = false) String search,
                                             @ParameterObject @Valid @ModelAttribute PageQuery page) {
        return leaveService.getManagerRequests(currentUserService.fromJwt(jwt), status, leaveTypeId,
                department, fromDate, toDate, search, page.toPageable());
    }

    @GetMapping("/team")
    public PageDto<EmployeeDto> team(@AuthenticationPrincipal Jwt jwt,
                                     @RequestParam(required = false) String search,
                                     @RequestParam(required = false) String department,
                                     @ParameterObject @Valid @ModelAttribute PageQuery page) {
        return leaveService.getTeam(currentUserService.fromJwt(jwt), search, department, page.toPageable());
    }

    @PutMapping("/requests/{id}/approve")
    public LeaveRequestDto approve(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @Valid @RequestBody ReviewRequest request) {
        User manager = currentUserService.fromJwt(jwt);
        return leaveService.approveAsManager(manager, id, request.comment());
    }

    @PutMapping("/requests/{id}/reject")
    public LeaveRequestDto reject(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                  @Valid @RequestBody ReviewRequest request) {
        User manager = currentUserService.fromJwt(jwt);
        return leaveService.rejectAsManager(manager, id, request.comment());
    }
}
