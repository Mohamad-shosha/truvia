package com.nextrisk.remediation.repository;

import com.nextrisk.remediation.entity.RemediationCap;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RemediationCapRepository extends JpaRepository<RemediationCap, Long> {
    Optional<RemediationCap> findByCapCode(String capCode);
    List<RemediationCap> findAllByOrderByCapCodeDesc();
}
