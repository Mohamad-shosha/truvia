package com.nextrisk.evidence;

/** Enums for the Evidence Repository & AI Verification module. */
public final class EvidenceRepoEnums {

    private EvidenceRepoEnums() {
    }

    public enum FileType {
        PDF_DOCUMENT("PDF Document"),
        CSV_SPREADSHEET("CSV Spreadsheet"),
        LOG_FILE("Log File"),
        JSON_CONFIG("JSON Config"),
        IMAGE_SCREENSHOT("Image / Screenshot"),
        OTHER("Other");

        private final String label;
        FileType(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum FrameworkScope {
        BOTH_ISO_PCI("Both (ISO 27001 & PCI-DSS)"),
        ISO_27001("ISO 27001:2022"),
        PCI_DSS("PCI-DSS v4.0");

        private final String label;
        FrameworkScope(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum CollectionMethod {
        AUTOMATED("Automated"),
        MANUAL("Manual");

        private final String label;
        CollectionMethod(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum AiCheckStatus {
        VERIFIED("Verified"),
        AI_FLAGGED("AI Flagged"),
        PENDING("Pending");

        private final String label;
        AiCheckStatus(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum ReviewStatus {
        APPROVED("Approved"),
        PENDING_REVIEW("Pending Review"),
        AI_FLAGGED("AI Flagged"),
        RESUBMISSION_REQUESTED("Resubmission Requested"),
        EXPIRED("Expired");

        private final String label;
        ReviewStatus(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum CollectionCadence {
        MONTHLY("Monthly", 1),
        QUARTERLY("Quarterly", 3),
        SEMI_ANNUAL("Semi-Annual", 6),
        ANNUAL("Annual", 12);

        private final String label;
        private final int months;
        CollectionCadence(String label, int months) { this.label = label; this.months = months; }
        public String label() { return label; }
        public int months() { return months; }
    }
}
