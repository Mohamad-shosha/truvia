package com.nextrisk.risk;

/** Value types of the risk register. */
public final class RiskEnums {

    private RiskEnums() {
    }

    public enum Status { OPEN, IN_PROGRESS, CLOSED }

    public enum Treatment { MITIGATE, ACCEPT, TRANSFER, AVOID }

    public enum ControlEffectiveness {
        EFFECTIVE("Effective"),
        PARTIALLY_EFFECTIVE("Partially Effective"),
        INEFFECTIVE("Ineffective");

        private final String label;

        ControlEffectiveness(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum ReviewFrequency {
        WEEKLY("Weekly"),
        BI_WEEKLY("Bi-Weekly"),
        MONTHLY("Monthly"),
        QUARTERLY("Quarterly"),
        SEMI_ANNUALLY("Semi-Annually"),
        ANNUALLY("Annually");

        private final String label;

        ReviewFrequency(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /**
     * Band of a likelihood x impact score (1-25), matching the 5x5 heat map:
     * 1-4 low, 5-9 medium, 10-15 high, 16-25 critical.
     */
    public enum Level {
        LOW, MEDIUM, HIGH, CRITICAL;

        public static Level of(int score) {
            if (score >= 16) {
                return CRITICAL;
            }
            if (score >= 10) {
                return HIGH;
            }
            if (score >= 5) {
                return MEDIUM;
            }
            return LOW;
        }

        public boolean atLeastHigh() {
            return this == HIGH || this == CRITICAL;
        }
    }
}
