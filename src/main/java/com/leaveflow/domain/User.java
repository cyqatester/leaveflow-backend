package com.leaveflow.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "users", indexes = {
        @Index(name = "idx_users_manager_id", columnList = "manager_id"),
        @Index(name = "idx_users_manager_active_name", columnList = "manager_id,active,last_name,first_name"),
        @Index(name = "idx_users_active_role_name", columnList = "active,role,last_name,first_name")
})
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Column(nullable = false, unique = true, length = 180)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", foreignKey = @ForeignKey(name = "fk_users_department"))
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    private User manager;

    @Column(nullable = false)
    private boolean active = true;

    protected User() { }

    public User(String firstName, String lastName, String email, String passwordHash,
                Role role, Department department, User manager) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.department = department;
        this.manager = manager;
        this.active = true;
    }

    public Long getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getFullName() { return firstName + " " + lastName; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public String getDepartment() { return department == null ? null : department.getName(); }
    public Department getDepartmentEntity() { return department; }
    public User getManager() { return manager; }
    public boolean isActive() { return active; }

    public void updateProfile(String firstName, String lastName, String email, Role role,
                              Department department, User manager) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.role = role;
        this.department = department;
        this.manager = manager;
    }

    public void setDepartment(Department department) { this.department = department; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setManager(User manager) { this.manager = manager; }
    public void setActive(boolean active) { this.active = active; }
}
