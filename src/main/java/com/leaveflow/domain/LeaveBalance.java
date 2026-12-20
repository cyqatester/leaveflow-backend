package com.leaveflow.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "leave_balances", uniqueConstraints = {
        @UniqueConstraint(name = "uk_leave_balance_user_type", columnNames = {"user_id", "leave_type_id"})
})
public class LeaveBalance {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leave_type_id", nullable = false)
    private LeaveType leaveType;

    @Column(name = "allocated_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal allocatedDays;

    @Column(name = "used_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal usedDays;

    protected LeaveBalance() { }

    public LeaveBalance(User user, LeaveType leaveType, BigDecimal allocatedDays, BigDecimal usedDays) {
        this.user = user;
        this.leaveType = leaveType;
        this.allocatedDays = allocatedDays;
        this.usedDays = usedDays;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public LeaveType getLeaveType() { return leaveType; }
    public BigDecimal getAllocatedDays() { return allocatedDays; }
    public BigDecimal getUsedDays() { return usedDays; }
    public BigDecimal getAvailableDays() { return allocatedDays.subtract(usedDays); }
    public void addUsedDays(BigDecimal days) { this.usedDays = this.usedDays.add(days); }
}
