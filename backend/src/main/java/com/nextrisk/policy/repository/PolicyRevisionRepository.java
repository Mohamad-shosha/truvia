package com.nextrisk.policy.repository;

import com.nextrisk.policy.entity.PolicyRevision;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyRevisionRepository extends JpaRepository<PolicyRevision, Long> {
    List<PolicyRevision> findByPolicyIdOrderByRevisionDateDescIdDesc(Long policyId);
}
