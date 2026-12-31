package com.nextrisk.remediation.repository;

import com.nextrisk.remediation.entity.RemediationCapMilestone;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RemediationCapMilestoneRepository extends JpaRepository<RemediationCapMilestone, Long> {
    List<RemediationCapMilestone> findByCapIdOrderBySortOrderAscIdAsc(Long capId);
}
