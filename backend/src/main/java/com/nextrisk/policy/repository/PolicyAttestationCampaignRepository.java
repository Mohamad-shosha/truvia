package com.nextrisk.policy.repository;

import com.nextrisk.policy.entity.PolicyAttestationCampaign;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyAttestationCampaignRepository extends JpaRepository<PolicyAttestationCampaign, Long> {
    List<PolicyAttestationCampaign> findAllByOrderByCampaignCodeAsc();
    List<PolicyAttestationCampaign> findByPolicyIdOrderByCampaignCodeAsc(Long policyId);
}
