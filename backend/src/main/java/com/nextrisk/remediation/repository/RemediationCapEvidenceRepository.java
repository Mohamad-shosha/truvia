package com.nextrisk.remediation.repository;

import com.nextrisk.remediation.entity.RemediationCapEvidence;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RemediationCapEvidenceRepository extends JpaRepository<RemediationCapEvidence, Long> {
    List<RemediationCapEvidence> findByCapIdOrderByUploadedAtDescIdDesc(Long capId);
}
