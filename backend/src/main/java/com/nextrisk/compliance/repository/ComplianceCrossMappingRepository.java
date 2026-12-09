package com.nextrisk.compliance.repository;

import com.nextrisk.compliance.entity.ComplianceCrossMapping;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceCrossMappingRepository extends JpaRepository<ComplianceCrossMapping, Long> {

    List<ComplianceCrossMapping> findAllByOrderByIdAsc();
}
