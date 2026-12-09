package com.nextrisk.compliance.repository;

import com.nextrisk.compliance.entity.ComplianceControl;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceControlRepository extends JpaRepository<ComplianceControl, Long> {

    Optional<ComplianceControl> findByControlCodeIgnoreCase(String controlCode);

    boolean existsByControlCodeIgnoreCase(String controlCode);

    List<ComplianceControl> findAllByOrderByUpdatedAtDescIdDesc();
}
