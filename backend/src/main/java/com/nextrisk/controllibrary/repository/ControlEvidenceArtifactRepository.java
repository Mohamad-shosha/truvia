package com.nextrisk.controllibrary.repository;

import com.nextrisk.controllibrary.entity.ControlEvidenceArtifact;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ControlEvidenceArtifactRepository extends JpaRepository<ControlEvidenceArtifact, Long> {

    List<ControlEvidenceArtifact> findByControlIdOrderByCreatedAtDescIdDesc(Long controlId);
}
