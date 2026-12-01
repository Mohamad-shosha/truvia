package com.nextrisk.admin;

import com.nextrisk.auth.entity.Role;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reference definition of each operational role: what it is responsible for and its standard module access
 * (the Role Directory). The same module list is the default sidebar visibility that per-user overrides adjust.
 */
public final class RoleCatalog {

    public record Module(String key, String label) {
    }

    public record RoleDefinition(String role, String title, String description, String icon, List<Module> modules) {
    }

    private static Module m(String label) {
        String key = label.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return new Module(key, label);
    }

    private static final Map<String, RoleDefinition> ROLES = new LinkedHashMap<>();

    static {
        put(Role.GRC_ANALYST, "GRC Analyst",
                "Responsible for mapping compliance frameworks, managing continuous enterprise risk registers, "
                        + "and auditing internal controls and evidence.", "shield",
                "Dashboard", "Risk Register", "Assets & Business Services", "Vulnerability & CVE Intel",
                "Compliance (ISO/PCI)", "Control Library (Annex A)", "Evidence Repository", "Policy Lifecycle",
                "Risk Exceptions", "Remediation & CAP", "Third-Party Vendors", "Internal Audits");
        put(Role.CISO, "CISO (Chief Information Security Officer)",
                "Oversees overall cybersecurity governance, security strategy, board-level reporting, "
                        + "enterprise risk posture, and regulatory alignment.", "trend",
                "Dashboard", "Risk Register", "Compliance Overview", "Board Metrics & VaR",
                "Executive Reports", "Incident Overview", "Policy Lifecycle", "Third-Party Risk",
                "Audit Readiness", "Budget & Resource Allocation", "Threat Landscape", "Security Strategy");
        put(Role.SOC_ANALYST, "SOC Analyst",
                "Conducts real-time threat telemetry monitoring, incident triage, security alert handling, "
                        + "and SIEM log investigation.", "bolt",
                "Dashboard", "Live Threat Feed", "Incident Triage", "Alert Management",
                "Log Analysis (SIEM)", "Threat Intelligence", "Vulnerability & CVE Intel", "Playbook Automation",
                "Shift Handover", "Escalation Queue", "Network Traffic", "Endpoint Security");
        put(Role.IT_MANAGER, "IT Manager",
                "Manages infrastructure resilience, patch deployment schedules, endpoint configurations, "
                        + "system uptime, and IT service desk coordination.", "server",
                "Dashboard", "Asset Inventory", "Patch Management", "System Health",
                "Network Infrastructure", "Vulnerability & CVE Intel", "IT Service Desk", "Backup & Recovery",
                "User Access Management", "Cloud Infrastructure", "Endpoint Security", "Change Management");
        put(Role.PENTESTER, "Penetration Tester",
                "Executes adversary attack simulations, vulnerability verification, exploit validation, "
                        + "and red team security testing.", "code",
                "Dashboard", "Attack Path Mapping", "Vulnerability & CVE Intel", "Exploit Validation",
                "Red Team Operations", "Reconnaissance", "Asset Discovery", "Report Generation",
                "Remediation Tracking", "Scope Management", "Tool Integrations", "Compliance Validation");
        put(Role.EXEC_MGMT, "Executive Management",
                "Reviews organizational cyber exposure, financial value-at-risk (VaR), corporate compliance "
                        + "standing, and strategic investment decisions.", "building",
                "Dashboard", "Executive Risk Overview", "Financial Impact (VaR)", "Compliance Status",
                "Strategic KPIs", "Board Reports", "Incident Trends", "Threat Landscape",
                "Budget Overview", "Regulatory Updates", "Third-Party Risk", "Security Posture");
    }

    private static void put(String role, String title, String description, String icon, String... modules) {
        ROLES.put(role, new RoleDefinition(role, title, description, icon, List.of(modules).stream().map(RoleCatalog::m).toList()));
    }

    private RoleCatalog() {
    }

    public static List<RoleDefinition> all() {
        return List.copyOf(ROLES.values());
    }

    public static Optional<RoleDefinition> of(String role) {
        return Optional.ofNullable(ROLES.get(role));
    }

    /** Standard modules of a role; administrators and unknown roles get the dashboard only. */
    public static List<Module> modulesFor(String role) {
        return of(role).map(RoleDefinition::modules).orElse(List.of(m("Dashboard")));
    }
}
