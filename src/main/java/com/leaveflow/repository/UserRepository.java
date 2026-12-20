package com.leaveflow.repository;

import com.leaveflow.domain.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {
    @EntityGraph(attributePaths = "manager")
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByDepartment_Id(Long departmentId);

    @Override
    @EntityGraph(attributePaths = "manager")
    Page<User> findAll(Specification<User> specification, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    long countByRoleAndActiveTrue(com.leaveflow.domain.Role role);

    @Query(value = """
            select
              (select count(*) from users where active = true and role = 'EMPLOYEE') as employees,
              (select count(*) from users where active = true and role = 'MANAGER') as managers,
              (select count(*) from leave_requests where status = 'PENDING') as pending,
              (select count(*) from leave_requests where status = 'APPROVED') as approved,
              (select count(*) from leave_requests where status = 'REJECTED') as rejected
            """, nativeQuery = true)
    AdminSummaryProjection getAdminSummary();

    interface AdminSummaryProjection {
        long getEmployees();
        long getManagers();
        long getPending();
        long getApproved();
        long getRejected();
    }
}
