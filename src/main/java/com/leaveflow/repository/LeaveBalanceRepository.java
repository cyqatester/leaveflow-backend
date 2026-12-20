package com.leaveflow.repository;

import com.leaveflow.domain.LeaveBalance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long>,
        JpaSpecificationExecutor<LeaveBalance> {

    @Override
    @EntityGraph(attributePaths = "leaveType")
    Page<LeaveBalance> findAll(Specification<LeaveBalance> specification, Pageable pageable);

    Optional<LeaveBalance> findByUserIdAndLeaveTypeId(Long userId, Long leaveTypeId);

    @Modifying
    @Query("delete from LeaveBalance b where b.user.id = :userId")
    int deleteByUserId(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from LeaveBalance b where b.user.id = :userId and b.leaveType.id = :leaveTypeId")
    Optional<LeaveBalance> findByUserIdAndLeaveTypeIdForUpdate(@Param("userId") Long userId,
                                                               @Param("leaveTypeId") Long leaveTypeId);
}
