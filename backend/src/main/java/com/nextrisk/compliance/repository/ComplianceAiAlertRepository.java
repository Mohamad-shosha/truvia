package com.nextrisk.compliance.repository;

import com.nextrisk.compliance.entity.ComplianceAiAlert;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceAiAlertRepository extends JpaRepository<ComplianceAiAlert, Long> {

    List<ComplianceAiAlert> findByResolvedFalseOrderByCreatedAtDescIdDesc();
}
