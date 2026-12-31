package com.nextrisk.controllibrary;

/** Enums for the ISO/IEC 27001:2022 Annex A Control Library & SoA module. */
public final class ControlLibraryEnums {

    private ControlLibraryEnums() {
    }

    public enum AnnexTheme {
        A5_ORGANIZATIONAL("A.5", "A.5 Organizational Controls", 37),
        A6_PEOPLE("A.6", "A.6 People Controls", 8),
        A7_PHYSICAL("A.7", "A.7 Physical Controls", 14),
        A8_TECHNOLOGICAL("A.8", "A.8 Technological Controls", 34);

        private final String code;
        private final String label;
        private final int isoTotalControls;

        AnnexTheme(String code, String label, int isoTotalControls) {
            this.code = code;
            this.label = label;
            this.isoTotalControls = isoTotalControls;
        }

        public String code() { return code; }
        public String label() { return label; }
        public int isoTotalControls() { return isoTotalControls; }
    }

    public enum JustificationReason {
        REGULATORY("Regulatory"),
        RISK_ASSESSMENT("Risk Assessment"),
        CONTRACTUAL("Contractual"),
        BUSINESS_REQ("Business Req"),
        NOT_APPLICABLE("Not Applicable");

        private final String label;
        JustificationReason(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum ImplementationStatus {
        IMPLEMENTED("Implemented"),
        PARTIAL("Partial"),
        NOT_IMPLEMENTED("Not Implemented");

        private final String label;
        ImplementationStatus(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum ControlEffectiveness {
        EFFECTIVE("Effective"),
        PARTIALLY_EFFECTIVE("Partially Effective"),
        INEFFECTIVE("Ineffective");

        private final String label;
        ControlEffectiveness(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum ControlType {
        PREVENTIVE("Preventive"),
        DETECTIVE("Detective"),
        CORRECTIVE("Corrective");

        private final String label;
        ControlType(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum CybersecurityConcept {
        IDENTIFY("Identify"),
        PROTECT("Protect"),
        DETECT("Detect"),
        RESPOND("Respond"),
        RECOVER("Recover");

        private final String label;
        CybersecurityConcept(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum SecurityDomain {
        GOVERNANCE_ECOSYSTEM("Governance & Ecosystem"),
        PROTECTION("Protection"),
        DEFENCE("Defence"),
        RESILIENCE("Resilience");

        private final String label;
        SecurityDomain(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum EvidenceType {
        POLICY("Policy"),
        AUDIT_REPORT("Audit Report"),
        CONFIG_LOG("Config Log"),
        SCREENSHOT("Screenshot"),
        CERTIFICATE("Certificate");

        private final String label;
        EvidenceType(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum EvidenceStatus {
        VERIFIED("Verified"),
        PENDING_REVIEW("Pending Review"),
        REJECTED("Rejected");

        private final String label;
        EvidenceStatus(String label) { this.label = label; }
        public String label() { return label; }
    }
}
