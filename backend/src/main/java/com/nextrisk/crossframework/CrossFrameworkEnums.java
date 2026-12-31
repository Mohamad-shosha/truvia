package com.nextrisk.crossframework;

/** Value types for Cross-Framework Mapping & Control Harmonization (UCM). */
public final class CrossFrameworkEnums {

    private CrossFrameworkEnums() {
    }

    public enum FrameworkKey {
        ISO_27001("ISO/IEC 27001:2022"),
        PCI_DSS("PCI-DSS v4.0"),
        NIST_CSF("NIST CSF 2.0"),
        SOC_2("SOC 2 Type II"),
        CIS_V8("CIS Controls v8");

        private final String label;
        FrameworkKey(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum EquivalenceType {
        EXACT_1_TO_1("Exact 1:1"),
        SUPERSET("Superset"),
        PARTIAL_OVERLAP("Partial Overlap");

        private final String label;
        EquivalenceType(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum HarmonizationStatus {
        HARMONIZED("Harmonized"),
        PARTIAL_GAP("Partial Gap"),
        CASCADING_FAIL("Cascading Fail"),
        PENDING_VERIFICATION("Pending Verification");

        private final String label;
        HarmonizationStatus(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum EvidenceVerificationStatus {
        VERIFIED("Verified"),
        PENDING_VERIFICATION("Pending Verification"),
        FLAGGED_GAP("Flagged Gap");

        private final String label;
        EvidenceVerificationStatus(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum CascadeSourceType {
        OFFENSIVE_PENTEST("Offensive PenTest"),
        DEFENSIVE_SOC("Defensive SOC"),
        THREAT_INTEL("Threat Intel");

        private final String label;
        CascadeSourceType(String label) { this.label = label; }
        public String label() { return label; }
    }
}
