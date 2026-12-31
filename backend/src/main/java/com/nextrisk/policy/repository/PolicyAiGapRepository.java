package com.nextrisk.policy.repository;

import com.nextrisk.policy.PolicyEnums.AiGapStatus;
import com.nextrisk.policy.entity.PolicyAiGap;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyAiGapRepository extends JpaRepository<PolicyAiGap, Long> {
    List<PolicyAiGap> findAllByOrderByGapCodeAsc();
    long countByPolicyIdAndStatus(Long policyId, AiGapStatus status);
}
