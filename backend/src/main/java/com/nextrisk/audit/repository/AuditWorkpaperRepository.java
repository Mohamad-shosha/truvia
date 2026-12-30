package com.nextrisk.audit.repository;

import com.nextrisk.audit.entity.AuditWorkpaper;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditWorkpaperRepository extends JpaRepository<AuditWorkpaper, Long> {

    List<AuditWorkpaper> findAllByOrderByIdAsc();

    List<AuditWorkpaper> findByAuditIdOrderByIdAsc(Long auditId);
}
