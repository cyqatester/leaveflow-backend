package com.leaveflow.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "leave_types", indexes = {
        @Index(name = "idx_leave_type_active_name", columnList = "active,name")
})
public class LeaveType {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String name;

    @Column(nullable = false)
    private boolean paid;

    @Column(nullable = false)
    private boolean active = true;

    protected LeaveType() { }

    public LeaveType(String name, boolean paid) {
        this.name = name;
        this.paid = paid;
        this.active = true;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public boolean isPaid() { return paid; }
    public boolean isActive() { return active; }
}
