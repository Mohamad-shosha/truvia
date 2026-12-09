package com.nextrisk.compliance.repository;

import com.nextrisk.compliance.entity.ComplianceEvidence;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceEvidenceRepository extends JpaRepository<ComplianceEvidence, Long> {

    List<ComplianceEvidence> findByControlIdOrderByCreatedAtDescIdDesc(Long controlId);

    long countByControlId(Long controlId);
}
