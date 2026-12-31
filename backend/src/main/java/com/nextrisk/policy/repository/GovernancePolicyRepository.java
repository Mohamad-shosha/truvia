package com.nextrisk.policy.repository;

import com.nextrisk.policy.entity.GovernancePolicy;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GovernancePolicyRepository extends JpaRepository<GovernancePolicy, Long> {
    Optional<GovernancePolicy> findByPolicyCode(String policyCode);
    List<GovernancePolicy> findAllByOrderByPolicyCodeAsc();
}
