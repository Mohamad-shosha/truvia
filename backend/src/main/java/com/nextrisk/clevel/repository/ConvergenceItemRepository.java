package com.nextrisk.clevel.repository;

import com.nextrisk.clevel.entity.ConvergenceItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConvergenceItemRepository extends JpaRepository<ConvergenceItem, Long> {

    List<ConvergenceItem> findAllByOrderByBusinessRiskScoreDescIdAsc();
}
