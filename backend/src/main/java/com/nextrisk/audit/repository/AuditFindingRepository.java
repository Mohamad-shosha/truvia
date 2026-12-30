package com.nextrisk.audit.repository;

import com.nextrisk.audit.entity.AuditFinding;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditFindingRepository extends JpaRepository<AuditFinding, Long> {

    List<AuditFinding> findAllByOrderByIdAsc();

    List<AuditFinding> findByAuditIdOrderByIdAsc(Long auditId);
}
