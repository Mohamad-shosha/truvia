package com.nextrisk.compliance.repository;

import com.nextrisk.compliance.entity.ComplianceChecklistItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceChecklistItemRepository extends JpaRepository<ComplianceChecklistItem, Long> {

    List<ComplianceChecklistItem> findAllByOrderByCategoryAscDisplayOrderAscIdAsc();
}
