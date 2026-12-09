package com.nextrisk.risk.repository;

import com.nextrisk.risk.entity.RiskComment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskCommentRepository extends JpaRepository<RiskComment, Long> {

    List<RiskComment> findByRiskIdOrderByCreatedAtDescIdDesc(Long riskId);
}
