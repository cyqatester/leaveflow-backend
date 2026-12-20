package com.leaveflow.controller;

import com.leaveflow.domain.User;
import com.leaveflow.dto.ApiDtos.*;
import com.leaveflow.dto.PageQuery;
import com.leaveflow.service.CurrentUserService;
import com.leaveflow.service.LeaveService;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import com.leaveflow.domain.LeaveStatus;

@RestController
@RequestMapping("/api/leave")
public class LeaveController {
    private final LeaveService leaveService;
    private final CurrentUserService currentUserService;

    public LeaveController(LeaveService leaveService, CurrentUserService currentUserService) {
        this.leaveService = leaveService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/types")
    public PageDto<LeaveTypeDto> types(@RequestParam(required = false) String search,
                                       @RequestParam(required = false) Boolean paid,
                                       @ParameterObject @Valid @ModelAttribute PageQuery page) {
        return leaveService.getLeaveTypes(search, paid, page.toPageable());
    }

    @GetMapping("/balances")
    public PageDto<LeaveBalanceDto> balances(@AuthenticationPrincipal Jwt jwt,
                                             @RequestParam(required = false) String search,
                                             @RequestParam(required = false) Boolean paid,
                                             @ParameterObject @Valid @ModelAttribute PageQuery page) {
        return leaveService.getBalances(currentUserService.fromJwt(jwt), search, paid, page.toPageable());
    }

    @PostMapping("/requests")
    public LeaveRequestDto create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateLeaveRequest request) {
        return leaveService.createRequest(currentUserService.fromJwt(jwt), request);
    }

    @GetMapping("/requests/me")
    public PageDto<LeaveRequestDto> myRequests(@AuthenticationPrincipal Jwt jwt,
                                               @RequestParam(required = false) LeaveStatus status,
                                               @RequestParam(required = false) Long leaveTypeId,
                                               @RequestParam(required = false) LocalDate fromDate,
                                               @RequestParam(required = false) LocalDate toDate,
                                               @RequestParam(required = false) String search,
                                               @ParameterObject @Valid @ModelAttribute PageQuery page) {
        return leaveService.getMyRequests(currentUserService.fromJwt(jwt), status, leaveTypeId,
                fromDate, toDate, search, page.toPageable());
    }

    @PutMapping("/requests/{id}/cancel")
    public LeaveRequestDto cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        User employee = currentUserService.fromJwt(jwt);
        return leaveService.cancelMyRequest(employee, id);
    }
}
