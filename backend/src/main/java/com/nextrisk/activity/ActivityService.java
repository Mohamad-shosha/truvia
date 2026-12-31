package com.nextrisk.activity;

import com.nextrisk.auth.entity.User;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Records and lists activity-feed entries. Recording joins the caller's transaction. */
@Service
public class ActivityService {

    public static final String RISK_CREATED = "RISK_CREATED";
    public static final String RISK_UPDATED = "RISK_UPDATED";
    public static final String RISK_STATUS = "RISK_STATUS";
    public static final String RISK_DELETED = "RISK_DELETED";
    public static final String USER_CREATED = "USER_CREATED";
    public static final String USER_STATUS = "USER_STATUS";
    public static final String USER_PASSWORD_RESET = "USER_PASSWORD_RESET";
    public static final String ASSET_CREATED = "ASSET_CREATED";
    public static final String ASSET_UPDATED = "ASSET_UPDATED";
    public static final String ASSET_DELETED = "ASSET_DELETED";
    public static final String BUSINESS_SERVICE_CREATED = "BUSINESS_SERVICE_CREATED";
    public static final String BUSINESS_SERVICE_UPDATED = "BUSINESS_SERVICE_UPDATED";
    public static final String BUSINESS_SERVICE_DELETED = "BUSINESS_SERVICE_DELETED";
    public static final String COMPLIANCE_CONTROL_CREATED = "COMPLIANCE_CONTROL_CREATED";
    public static final String COMPLIANCE_CONTROL_UPDATED = "COMPLIANCE_CONTROL_UPDATED";
    public static final String COMPLIANCE_CONTROL_DELETED = "COMPLIANCE_CONTROL_DELETED";
    public static final String COMPLIANCE_GAP_REMEDIATED = "COMPLIANCE_GAP_REMEDIATED";
    public static final String COMPLIANCE_EVIDENCE_UPLOADED = "COMPLIANCE_EVIDENCE_UPLOADED";
    public static final String RISK_MATRIX_UPDATED = "RISK_MATRIX_UPDATED";
    public static final String RECOMMENDATION_APPLIED = "RECOMMENDATION_APPLIED";
    public static final String BOARD_MITIGATION_AUTHORIZED = "BOARD_MITIGATION_AUTHORIZED";
    public static final String BOARD_DECISION_APPROVED = "BOARD_DECISION_APPROVED";
    public static final String BOARD_REVIEW_REQUESTED = "BOARD_REVIEW_REQUESTED";
    public static final String CONTROL_LIBRARY_UPDATED = "CONTROL_LIBRARY_UPDATED";
    public static final String UCM_MAPPING_UPDATED = "UCM_MAPPING_UPDATED";
    public static final String UCM_EVIDENCE_VERIFIED = "UCM_EVIDENCE_VERIFIED";
    public static final String EVIDENCE_REPO_UPDATED = "EVIDENCE_REPO_UPDATED";
    public static final String INTERNAL_AUDIT_UPDATED = "INTERNAL_AUDIT_UPDATED";
    public static final String AUDIT_FINDING_UPDATED = "AUDIT_FINDING_UPDATED";
    public static final String POLICY_LIFECYCLE_UPDATED = "POLICY_LIFECYCLE_UPDATED";
    public static final String POLICY_CAMPAIGN_UPDATED = "POLICY_CAMPAIGN_UPDATED";
    public static final String REMEDIATION_CAP_UPDATED = "REMEDIATION_CAP_UPDATED";
    public static final String RISK_EXCEPTION_UPDATED = "RISK_EXCEPTION_UPDATED";
    public static final String VENDOR_TPRM_UPDATED = "VENDOR_TPRM_UPDATED";
    public static final String VULNERABILITY_UPDATED = "VULNERABILITY_UPDATED";

    private final ActivityEventRepository repository;

    public ActivityService(ActivityEventRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void record(User actor, String type, String title, String detail) {
        repository.save(new ActivityEvent(actor == null ? null : actor.getId(),
                actor == null ? null : actor.getFullName(), type, title, detail, false, Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> recent(int limit) {
        return repository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, Math.max(1, Math.min(limit, 50))))
                .stream().map(ActivityResponse::from).toList();
    }

    public record ActivityResponse(Long id, String type, String title, String detail, String actorName,
            boolean sample, Instant createdAt) {

        static ActivityResponse from(ActivityEvent e) {
            return new ActivityResponse(e.getId(), e.getType(), e.getTitle(), e.getDetail(), e.getActorName(),
                    e.isSample(), e.getCreatedAt());
        }
    }
}
