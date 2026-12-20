package com.leaveflow.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "leave_requests", indexes = {
        @Index(name = "idx_leave_request_employee", columnList = "employee_id"),
        @Index(name = "idx_leave_request_status", columnList = "status"),
        @Index(name = "idx_leave_request_dates", columnList = "start_date,end_date"),
        @Index(name = "idx_leave_request_employee_submitted", columnList = "employee_id,submitted_at,id"),
        @Index(name = "idx_leave_request_status_submitted", columnList = "status,submitted_at,id"),
        @Index(name = "idx_leave_request_submitted", columnList = "submitted_at,id"),
        @Index(name = "idx_leave_request_employee_status_dates",
                columnList = "employee_id,status,start_date,end_date"),
        @Index(name = "idx_leave_request_type_submitted", columnList = "leave_type_id,submitted_at,id")
})
public class LeaveRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private User employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leave_type_id", nullable = false)
    private LeaveType leaveType;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "duration_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal durationDays;

    @Column(nullable = false, columnDefinition = "text")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveStatus status;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;

    @Column(name = "reviewer_comment", columnDefinition = "text")
    private String reviewerComment;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    protected LeaveRequest() { }

    public LeaveRequest(User employee, LeaveType leaveType, LocalDate startDate, LocalDate endDate,
                        BigDecimal durationDays, String reason) {
        this.employee = employee;
        this.leaveType = leaveType;
        this.startDate = startDate;
        this.endDate = endDate;
        this.durationDays = durationDays;
        this.reason = reason;
        this.status = LeaveStatus.PENDING;
        this.submittedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public User getEmployee() { return employee; }
    public LeaveType getLeaveType() { return leaveType; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public BigDecimal getDurationDays() { return durationDays; }
    public String getReason() { return reason; }
    public LeaveStatus getStatus() { return status; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public User getReviewer() { return reviewer; }
    public String getReviewerComment() { return reviewerComment; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }

    public void review(User reviewer, LeaveStatus status, String comment) {
        this.reviewer = reviewer;
        this.status = status;
        this.reviewerComment = comment;
        this.reviewedAt = LocalDateTime.now();
    }

    public void cancel() {
        this.status = LeaveStatus.CANCELLED;
    }
}
