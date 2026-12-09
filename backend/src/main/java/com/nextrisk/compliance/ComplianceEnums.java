package com.nextrisk.compliance;

/** Enums for the Compliance (ISO 27001:2022 & PCI-DSS v4.0) module. */
public final class ComplianceEnums {

    private ComplianceEnums() {
    }

    public enum ComplianceFramework {
        ISO_27001_2022("ISO 27001:2022"),
        PCI_DSS_V4("PCI-DSS v4.0");

        private final String label;

        ComplianceFramework(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum ComplianceStatus {
        COMPLIANT("Compliant"),
        PARTIAL("Partial"),
        NON_COMPLIANT("Non-Compliant");

        private final String label;

        ComplianceStatus(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum GapSeverity {
        CRITICAL("Critical", 4),
        HIGH("High", 3),
        MEDIUM("Medium", 2),
        LOW("Low", 1);

        private final String label;
        private final int rank;

        GapSeverity(String label, int rank) {
            this.label = label;
            this.rank = rank;
        }

        public String label() {
            return label;
        }

        public int rank() {
            return rank;
        }
    }

    public enum ThemeGroup {
        ISO_A5_ORGANIZATIONAL(ComplianceFramework.ISO_27001_2022, "A.5 Organizational"),
        ISO_A6_PEOPLE(ComplianceFramework.ISO_27001_2022, "A.6 People"),
        ISO_A7_PHYSICAL(ComplianceFramework.ISO_27001_2022, "A.7 Physical"),
        ISO_A8_TECHNOLOGICAL(ComplianceFramework.ISO_27001_2022, "A.8 Technological"),
        PCI_REQ_1_2(ComplianceFramework.PCI_DSS_V4, "Req 1–2 Network & Config"),
        PCI_REQ_3_4(ComplianceFramework.PCI_DSS_V4, "Req 3–4 Cardholder Data & Crypto"),
        PCI_REQ_5_6(ComplianceFramework.PCI_DSS_V4, "Req 5–6 Malware & Secure Dev"),
        PCI_REQ_7_8(ComplianceFramework.PCI_DSS_V4, "Req 7–8 Access & MFA"),
        PCI_REQ_9_10(ComplianceFramework.PCI_DSS_V4, "Req 9–10 Physical & Logging"),
        PCI_REQ_11_12(ComplianceFramework.PCI_DSS_V4, "Req 11–12 Testing & Policy");

        private final ComplianceFramework framework;
        private final String label;

        ThemeGroup(ComplianceFramework framework, String label) {
            this.framework = framework;
            this.label = label;
        }

        public ComplianceFramework framework() {
            return framework;
        }

        public String label() {
            return label;
        }

        /** Infers the theme/requirement group from framework + domain + control code when not explicitly provided. */
        public static ThemeGroup infer(ComplianceFramework fw, String domain, String code) {
            String text = ((domain == null ? "" : domain) + " " + (code == null ? "" : code)).toLowerCase();
            if (fw == ComplianceFramework.ISO_27001_2022) {
                if (text.contains("a.5") || text.contains("organizat")) return ISO_A5_ORGANIZATIONAL;
                if (text.contains("a.6") || text.contains("people")) return ISO_A6_PEOPLE;
                if (text.contains("a.7") || text.contains("physical")) return ISO_A7_PHYSICAL;
                return ISO_A8_TECHNOLOGICAL;
            }
            if (text.matches(".*\\breq[\\s\\-]*([12])\\b.*") || text.contains("req-1") || text.contains("req-2")
                    || text.contains("network") || text.contains("config")) {
                return PCI_REQ_1_2;
            }
            if (text.matches(".*\\breq[\\s\\-]*([34])\\b.*") || text.contains("req-3") || text.contains("req-4")
                    || text.contains("cardholder") || text.contains("crypto") || text.contains("account data")) {
                return PCI_REQ_3_4;
            }
            if (text.matches(".*\\breq[\\s\\-]*([56])\\b.*") || text.contains("req-5") || text.contains("req-6")
                    || text.contains("malware") || text.contains("secure")) {
                return PCI_REQ_5_6;
            }
            if (text.matches(".*\\breq[\\s\\-]*([78])\\b.*") || text.contains("req-7") || text.contains("req-8")
                    || text.contains("access") || text.contains("mfa") || text.contains("authenticat")) {
                return PCI_REQ_7_8;
            }
            if (text.matches(".*\\breq[\\s\\-]*(9|10)\\b.*") || text.contains("req-9") || text.contains("req-10")
                    || text.contains("physical") || text.contains("log")) {
                return PCI_REQ_9_10;
            }
            return PCI_REQ_11_12;
        }
    }

    public enum EvidenceVerificationStatus {
        VERIFIED("Verified (Auditor Ready)"),
        PENDING_REVIEW("Pending Review"),
        REJECTED("Rejected");

        private final String label;

        EvidenceVerificationStatus(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum ChecklistCategory {
        PRE_AUDIT_PREPARATION("Pre-Audit Preparation"),
        EVIDENCE_COMPLETENESS("Evidence Completeness"),
        TECHNICAL_VALIDATION("Technical Validation"),
        MANAGEMENT_REVIEW("Management Review");

        private final String label;

        ChecklistCategory(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum AiAlertType {
        CVE_VIOLATION,
        AI_EVIDENCE_ALERT,
        AUDIT_MILESTONE
    }

    public enum AiAlertSeverity {
        CRITICAL,
        HIGH,
        MEDIUM,
        INFO
    }
}
