package com.nextrisk.dashboard.repository;

import com.nextrisk.dashboard.entity.RiskMatrixConfig;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskMatrixConfigRepository extends JpaRepository<RiskMatrixConfig, Long> {
}
