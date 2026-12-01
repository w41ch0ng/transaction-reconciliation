package com.mwcm.reconciliation.exception;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReconciliationExceptionRepository extends JpaRepository<ReconciliationException, UUID> {
    @Query("""
            SELECT e FROM ReconciliationException e
            WHERE e.institution.id = :institutionId
              AND (:status IS NULL OR e.status = :status)
              AND (:type IS NULL OR e.type = :type)
            ORDER BY e.description ASC, e.id ASC
            """)
    List<ReconciliationException> findForInstitution(
            @Param("institutionId") UUID institutionId,
            @Param("status") ExceptionStatus status,
            @Param("type") ExceptionType type);
}
