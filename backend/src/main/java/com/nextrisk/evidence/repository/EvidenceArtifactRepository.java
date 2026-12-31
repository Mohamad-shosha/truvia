package com.nextrisk.evidence.repository;

import com.nextrisk.evidence.entity.EvidenceArtifact;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceArtifactRepository extends JpaRepository<EvidenceArtifact, Long> {

    List<EvidenceArtifact> findAllByOrderByUpdatedAtDescIdDesc();
}
