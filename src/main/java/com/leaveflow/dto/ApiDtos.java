package com.leaveflow.dto;

import com.leaveflow.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;

public final class ApiDtos {
    private ApiDtos() { }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) { }

    public record ChangePasswordRequest(
            @NotBlank @Size(max = 72) String currentPassword,
            @NotBlank @Size(min = 8, max = 72) String newPassword
    ) { }

    public record UserDto(
            Long id, String firstName, String lastName, String fullName,
            String email, String role, String department, Long managerId
    ) { }

    public record DepartmentDto(Long id, String name) { }

    public record CreateDepartmentRequest(@NotBlank @Size(max = 100) String name) { }

    public record CreateUserRequest(
            @NotBlank @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @NotBlank @Email @Size(max = 180) String email,
            @NotNull Role role,
            @NotNull Long departmentId,
            Long managerId,
            @NotBlank @Size(min = 8, max = 72) String password
    ) { }

    public record UpdateUserRequest(
            @NotBlank @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @NotBlank @Email @Size(max = 180) String email,
            @NotNull Role role,
            @NotNull Long departmentId,
            Long managerId,
            @Size(min = 8, max = 72) String password
    ) { }

    public record LoginResponse(String accessToken, String tokenType, UserDto user) { }

    public record LeaveTypeDto(Long id, String name, boolean paid) { }

    public record LeaveBalanceDto(
            Long leaveTypeId, String leaveType, boolean paid,
            BigDecimal allocatedDays, BigDecimal usedDays, BigDecimal availableDays
    ) { }

    public record CreateLeaveRequest(
            @NotNull Long leaveTypeId,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            boolean halfDay,
            @NotBlank @Size(max = 2000) String reason
    ) { }

    public record ReviewRequest(@Size(max = 2000) String comment) { }

    public record LeaveRequestDto(
            Long id,
            Long employeeId,
            String employeeName,
            String employeeEmail,
            String department,
            Long leaveTypeId,
            String leaveType,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal durationDays,
            String reason,
            String status,
            String reviewerName,
            String reviewerComment,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt
    ) { }

    public record EmployeeDto(
            Long id, String firstName, String lastName, String fullName,
            String email, String role, Long departmentId, String department,
            Long managerId, String managerName
    ) { }

    public record MessageDto(String message) { }

    public record PageDto<T>(
            List<T> content, int page, int size, long totalElements,
            int totalPages, boolean first, boolean last
    ) {
        public static <T> PageDto<T> from(Page<T> result) {
            return new PageDto<>(result.getContent(), result.getNumber(), result.getSize(),
                    result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
        }
    }

    public record AdminSummaryDto(long employees, long managers, long pending, long approved, long rejected) { }
}
