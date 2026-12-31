package com.nextrisk.remediation;

public final class RemediationEnums {

    private RemediationEnums() {
    }

    public enum TriggerSource {
        VULNERABILITY_CVE("Vulnerability / CVE"),
        COMPLIANCE_GAP("Compliance Gap"),
        RISK_REGISTER("Risk Register"),
        EVIDENCE_FAILURE("Evidence Failure"),
        EXPIRING_EXCEPTION("Expiring Exception");

        private final String label;

        TriggerSource(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum CapPriority {
        CRITICAL("Critical", 4),
        HIGH("High", 3),
        MEDIUM("Medium", 2),
        LOW("Low", 1);

        private final String label;
        private final int weight;

        CapPriority(String label, int weight) {
            this.label = label;
            this.weight = weight;
        }

        public String getLabel() {
            return label;
        }

        public int getWeight() {
            return weight;
        }
    }

    public enum CapStage {
        ASSIGNED_PLANNED("Assigned & Planned", 1),
        IN_REMEDIATION("In Remediation", 2),
        PENDING_VERIFICATION("Pending Verification", 3),
        VERIFIED_CLOSED("Verified & Closed", 4);

        private final String label;
        private final int stepOrder;

        CapStage(String label, int stepOrder) {
            this.label = label;
            this.stepOrder = stepOrder;
        }

        public String getLabel() {
            return label;
        }

        public int getStepOrder() {
            return stepOrder;
        }

        public CapStage next() {
            return switch (this) {
                case ASSIGNED_PLANNED -> IN_REMEDIATION;
                case IN_REMEDIATION -> PENDING_VERIFICATION;
                case PENDING_VERIFICATION, VERIFIED_CLOSED -> VERIFIED_CLOSED;
            };
        }
    }
}
