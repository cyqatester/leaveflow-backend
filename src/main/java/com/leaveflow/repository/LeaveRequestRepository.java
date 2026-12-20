package com.leaveflow.repository;

import com.leaveflow.domain.LeaveRequest;
import com.leaveflow.domain.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long>,
        JpaSpecificationExecutor<LeaveRequest> {

    @Override
    @EntityGraph(attributePaths = {"employee", "leaveType", "reviewer"})
    Page<LeaveRequest> findAll(Specification<LeaveRequest> specification, Pageable pageable);

    @Modifying
    @Query("delete from LeaveRequest r where r.employee.id = :employeeId")
    int deleteByEmployeeId(@Param("employeeId") Long employeeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from LeaveRequest r where r.id = :id")
    Optional<LeaveRequest> findByIdForUpdate(@Param("id") Long id);

    @Query("select count(r) from LeaveRequest r " +
           "where r.employee.id = :employeeId and r.status in :statuses " +
           "and r.startDate <= :requestedEnd and r.endDate >= :requestedStart")
    long countOverlappingRequests(@Param("employeeId") Long employeeId,
                                  @Param("statuses") Collection<LeaveStatus> statuses,
                                  @Param("requestedEnd") LocalDate requestedEnd,
                                  @Param("requestedStart") LocalDate requestedStart);

    long countByStatus(LeaveStatus status);
}
