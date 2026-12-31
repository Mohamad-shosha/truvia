package com.nextrisk.audit;

/** Enums for Internal Audits & Assurance Management. */
public final class InternalAuditEnums {

    private InternalAuditEnums() {
    }

    public enum AuditFramework {
        ISO_27001_2022("ISO 27001:2022"),
        PCI_DSS_V4("PCI-DSS v4.0"),
        INTEGRATED("Integrated");

        private final String label;
        AuditFramework(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum AuditStage {
        PLANNED("Planned", 15),
        FIELDWORK("Fieldwork", 55),
        DRAFT_REPORT("Draft Report", 80),
        MANAGEMENT_RESPONSE("Management Response", 90),
        CLOSED("Closed", 100);

        private final String label;
        private final int defaultProgress;

        AuditStage(String label, int defaultProgress) {
            this.label = label;
            this.defaultProgress = defaultProgress;
        }

        public String label() { return label; }
        public int defaultProgress() { return defaultProgress; }

        public AuditStage next() {
            return switch (this) {
                case PLANNED -> FIELDWORK;
                case FIELDWORK -> DRAFT_REPORT;
                case DRAFT_REPORT -> MANAGEMENT_RESPONSE;
                case MANAGEMENT_RESPONSE, CLOSED -> CLOSED;
            };
        }
    }

    public enum FindingClassification {
        MAJOR_NCR("Major NCR"),
        MINOR_NCR("Minor NCR"),
        OFI("OFI");

        private final String label;
        FindingClassification(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum FindingStatus {
        OPEN("Open"),
        CAP_IN_PROGRESS("CAP In Progress"),
        PENDING_VERIFICATION("Pending Verification"),
        CLOSED("Closed");

        private final String label;
        FindingStatus(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum WorkpaperResult {
        PASS("Pass"),
        PARTIAL("Partial"),
        FAIL("Fail"),
        NOT_TESTED("Not Tested");

        private final String label;
        WorkpaperResult(String label) { this.label = label; }
        public String label() { return label; }
    }
}
