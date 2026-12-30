package com.nextrisk.audit.repository;

import com.nextrisk.audit.entity.InternalAudit;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InternalAuditRepository extends JpaRepository<InternalAudit, Long> {

    List<InternalAudit> findAllByOrderByTargetDateAscIdAsc();
}
