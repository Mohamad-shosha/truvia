package com.nextrisk.evidence.repository;

import com.nextrisk.evidence.entity.EvidenceAuditTrail;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceAuditTrailRepository extends JpaRepository<EvidenceAuditTrail, Long> {

    List<EvidenceAuditTrail> findByArtifactIdOrderByCreatedAtDescIdDesc(Long artifactId);
}
