package com.nextrisk.crossframework.repository;

import com.nextrisk.crossframework.entity.UcmSharedEvidence;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UcmSharedEvidenceRepository extends JpaRepository<UcmSharedEvidence, Long> {

    List<UcmSharedEvidence> findAllByOrderByEvidenceCodeAscIdAsc();

    boolean existsByEvidenceCodeIgnoreCase(String evidenceCode);
}
