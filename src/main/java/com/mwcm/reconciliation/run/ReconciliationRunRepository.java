package com.mwcm.reconciliation.run;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationRunRepository extends JpaRepository<ReconciliationRun, UUID> {}
