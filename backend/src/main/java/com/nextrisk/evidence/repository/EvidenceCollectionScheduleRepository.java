package com.nextrisk.evidence.repository;

import com.nextrisk.evidence.entity.EvidenceCollectionSchedule;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceCollectionScheduleRepository extends JpaRepository<EvidenceCollectionSchedule, Long> {

    List<EvidenceCollectionSchedule> findAllByOrderByNextDueDateAscIdAsc();
}
