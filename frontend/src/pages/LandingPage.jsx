import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import Logo from "../components/Logo";
import ThemeToggle from "../components/ThemeToggle";

const capabilities = [
  {
    title: "01 / Asset intelligence",
    description:
      "Know what you need to protect. Keep assets and their business context connected to the risks that affect them.",
  },
  {
    title: "02 / Risk management",
    description:
      "Bring risks into focus. Track ownership, assess exposure and keep remediation priorities visible.",
  },
  {
    title: "03 / Vulnerabilities & incidents",
    description:
      "Turn findings into follow-through. Review vulnerabilities and incidents alongside the assets they affect.",
  },
  {
    title: "04 / Compliance",
    description:
      "Keep controls and evidence together. Follow your progress against ISO/IEC 27001:2022 and PCI DSS v4.0.",
  },
  {
    title: "05 / AI advisor",
    description:
      "Explore AI-assisted recommendations with your team. Every output stays clearly labelled for human review.",
  },
  {
    title: "06 / Reports & workflows",
    description:
      "Give everyone a clear next step. Follow remediation tasks and communicate risk in role-based dashboards.",
  },
];

const workflowSteps = [
  {
    number: "01",
    title: "Build your picture",
    description:
      "Organise assets, record findings and bring the right context into your workspace.",
  },
  {
    number: "02",
    title: "Focus your attention",
    description:
      "Review risk, assess priorities and use AI advice as a starting point—not a final decision.",
  },
  {
    number: "03",
    title: "Move forward together",
    description:
      "Assign remediation, follow tasks and share progress through clear reports.",
  },
];

const treatmentSteps = [
  {
    owner: "01 / TRUVIA",
    title: "Assess the risk",
    description:
      "TRUVIA identifies and rates the Payment Gateway risk as Critical.",
  },
  {
    owner: "02 / AI ADVISOR",
    title: "Suggest controls",
    description:
      "The advisor suggests a patch and tighter admin access, with a reason for each.",
  },
  {
    owner: "03 / IT / SECURITY TEAM",
    title: "Implement controls",
    description:
      "The team reviews the suggestions and implements the chosen controls in its own systems.",
  },
  {
    owner: "04 / IT / SECURITY TEAM",
    title: "Register controls",
    description:
      "The team records what it implemented in TRUVIA and attaches evidence.",
  },
  {
    owner: "05 / TRUVIA",
    title: "Reassess the risk",
    description:
      "TRUVIA uses the registered controls and their impact to update the risk rating.",
  },
];

const roles = {
  "SOC Analyst": {
    category: "THREAT TRIAGE",
    title: "Incident queue",
    signalLabel: "Investigation priority",
    signal: "Critical finding",
    status: "P1 · Triage now",
    action: "Validate the Payment Gateway finding and confirm ownership.",
    actionLabel: "ESCALATION",
    followup: "Route to the Payments on-call owner.",
  },
  "GRC Analyst": {
    category: "CONTROL ASSURANCE",
    title: "Evidence workspace",
    signalLabel: "Control status",
    signal: "Patch evidence",
    status: "Evidence needed",
    action:
      "Link the finding to patch management and request proof of remediation.",
    actionLabel: "REVIEW TRAIL",
    followup: "Track evidence ownership and review status.",
  },
  CISO: {
    category: "PORTFOLIO EXPOSURE",
    title: "Risk oversight",
    signalLabel: "Current risk score",
    signal: "81 / 100",
    status: "Up 13 from 68",
    action: "Review how the finding changes enterprise exposure.",
    actionLabel: "DECISION FOCUS",
    followup: "Confirm remediation priority with service leadership.",
  },
  Executive: {
    category: "SERVICE CONTINUITY",
    title: "Business briefing",
    signalLabel: "Potentially affected",
    signal: "3 services",
    status: "Continuity at risk",
    action:
      "See which customer workflows may be delayed and where a decision is needed.",
    actionLabel: "DECISION FOCUS",
    followup: "Ask for a recovery plan and customer impact update.",
  },
};

const faqs = [
  {
    question: "Who is TRUVIA for?",
    answer:
      "TRUVIA is designed for security teams, GRC analysts and decision-makers who need a shared view of cyber risk and compliance.",
  },
  {
    question: "Does TRUVIA perform active security scans?",
    answer:
      "No. Active scanning and exploitation are outside the v1.0 scope. The platform focuses on managing assets, findings, risks and remediation.",
  },
  {
    question: "Does the AI make decisions for us?",
    answer:
      "No. AI output is decision support. Recommendations are labelled and require human review before your team takes action.",
  },
  {
    question: "Which compliance frameworks are in scope?",
    answer:
      "The current project covers ISO/IEC 27001:2022 and PCI DSS v4.0. Framework support does not imply certification.",
  },
];

const ui = {
  container: "mx-auto w-[calc(100%_-_2rem)] max-w-[var(--content-max-width)]",
  overline: "block text-[11px] font-medium leading-4 text-text-accent",
  button:
    "inline-flex min-h-11 items-center justify-center whitespace-nowrap rounded-lg border px-6 text-[13px] font-semibold transition hover:-translate-y-px focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[var(--accent-focus-ring)]",
  primaryButton:
    "border-transparent bg-[var(--accent-primary-cta)] !text-[var(--text-on-accent)] hover:bg-accent-hover hover:no-underline!",
  outlineButton:
    "border-border-input bg-bg-surface !text-text-primary hover:border-accent-primary hover:bg-bg-hover",
  card: "rounded-xl border border-border-default bg-bg-surface",
  section: "py-16 md:py-24",
  sectionTitle:
    "font-display text-4xl font-bold leading-tight tracking-tight text-text-primary md:text-[2.6rem]",
  footerLink:
    "text-[13px] leading-[18px] !font-normal !text-text-secondary transition hover:!text-text-accent hover:no-underline",
};

function LandingHeader() {
  const [menuOpen, setMenuOpen] = useState(false);
  const [activeSection, setActiveSection] = useState("");

  const closeMenu = () => setMenuOpen(false);

  useEffect(() => {
    const sectionIds = ["platform", "how-it-works", "compliance", "faqs"];
    const updateActiveSection = () => {
      const headerBottom =
        document.querySelector("header")?.getBoundingClientRect().bottom ?? 0;
      const activationLine = headerBottom + 72;
      let currentSection = "";

      sectionIds.forEach((sectionId) => {
        const section = document.getElementById(sectionId);
        if (section && section.getBoundingClientRect().top <= activationLine) {
          currentSection = sectionId;
        }
      });

      setActiveSection(currentSection);
    };

    updateActiveSection();
    window.addEventListener("scroll", updateActiveSection, { passive: true });
    window.addEventListener("resize", updateActiveSection);

    return () => {
      window.removeEventListener("scroll", updateActiveSection);
      window.removeEventListener("resize", updateActiveSection);
    };
  }, []);

  const navLinkClassName = (sectionId, widthClass) =>
    [
      "relative inline-flex flex-col py-3 leading-[18px] !no-underline !text-text-primary transition hover:!no-underline hover:!text-text-accent",
      "after:absolute after:bottom-2 after:left-0 after:h-[3px] after:w-full after:rounded-[2px] after:content-[''] after:transition-colors",
      "lg:h-11 lg:justify-start lg:gap-2 lg:py-0 lg:pt-[10px] lg:pb-[3px] lg:after:bottom-[3px]",
      activeSection === sectionId
        ? "font-semibold after:bg-accent-primary"
        : "font-normal after:bg-transparent",
      widthClass,
    ].join(" ");

  return (
    <header className="sticky top-0 z-20 border-b border-border-default bg-bg-page">
      <div className="flex flex-col items-center px-4 py-3 sm:px-8 sm:py-5">
        <div className="relative flex min-h-11 w-full max-w-[1152px] flex-wrap items-center justify-between gap-2 lg:h-11 lg:flex-nowrap lg:gap-6">
          <a
            className="inline-flex h-9 shrink-0 items-center text-text-accent"
            href="#top"
            aria-label="TRUVIA home"
            onClick={closeMenu}
          >
            <Logo
              size={32.90338897705078}
              markWidth={36}
              gap={12}
              wordmarkClassName="!mt-0 !font-ui !text-2xl !font-bold !leading-[30px] !tracking-normal"
            />
          </a>
          <button
            className="order-2 flex h-11 w-11 flex-col items-center justify-center gap-1 rounded-md border border-border-default bg-bg-surface lg:hidden"
            type="button"
            aria-label={
              menuOpen ? "Close navigation menu" : "Open navigation menu"
            }
            aria-expanded={menuOpen}
            aria-controls="landing-navigation"
            onClick={() => setMenuOpen((open) => !open)}
          >
            <span className="h-0.5 w-[18px] rounded bg-text-primary" />
            <span className="h-0.5 w-[18px] rounded bg-text-primary" />
            <span className="h-0.5 w-[18px] rounded bg-text-primary" />
          </button>
          <nav
            id="landing-navigation"
            className={`${menuOpen ? "flex" : "hidden"} absolute inset-x-0 top-full z-30 flex-col border-b border-border-default bg-bg-page px-5 py-2 text-sm font-semibold text-text-primary lg:static lg:flex lg:w-[335px] lg:shrink-0 lg:flex-row lg:items-center lg:gap-6 lg:border-0 lg:bg-transparent lg:p-0`}
            aria-label="Main navigation"
          >
            <a
              className={navLinkClassName(
                "platform",
                "lg:w-[58px] lg:shrink-0",
              )}
              href="#platform"
              aria-current={
                activeSection === "platform" ? "location" : undefined
              }
              onClick={() => {
                setActiveSection("platform");
                closeMenu();
              }}
            >
              Platform
            </a>
            <a
              className={navLinkClassName(
                "how-it-works",
                "lg:w-[88px] lg:shrink-0",
              )}
              href="#how-it-works"
              aria-current={
                activeSection === "how-it-works" ? "location" : undefined
              }
              onClick={() => {
                setActiveSection("how-it-works");
                closeMenu();
              }}
            >
              How it works
            </a>
            <a
              className={navLinkClassName(
                "compliance",
                "lg:w-[81px] lg:shrink-0",
              )}
              href="#compliance"
              aria-current={
                activeSection === "compliance" ? "location" : undefined
              }
              onClick={() => {
                setActiveSection("compliance");
                closeMenu();
              }}
            >
              Compliance
            </a>
            <a
              className={navLinkClassName("faqs", "lg:w-9 lg:shrink-0")}
              href="#faqs"
              aria-current={activeSection === "faqs" ? "location" : undefined}
              onClick={() => {
                setActiveSection("faqs");
                closeMenu();
              }}
            >
              FAQs
            </a>
          </nav>
          <div className="order-3 flex w-full shrink-0 items-center justify-end gap-3 lg:order-none lg:w-auto lg:border-l lg:border-border-default lg:pl-6">
            <ThemeToggle className="!h-11 !w-11 !rounded-md !border !border-[var(--border-strong)] !bg-bg-surface !text-text-primary [&_svg]:!h-5 [&_svg]:!w-5" />
            <Link
              className="flex h-11 w-[70px] min-h-11 items-center justify-center whitespace-nowrap rounded-lg px-4 py-3 font-ui text-[13px] font-semibold leading-4 !text-text-secondary no-underline hover:no-underline!"
              to="/login"
            >
              Log in
            </Link>
            <span
              className="hidden h-11 w-[105px] min-h-11 items-center justify-center rounded-lg border border-border-input bg-bg-surface px-4 py-2.5 font-ui text-[13px] font-semibold leading-4 text-text-secondary xl:inline-flex"
              title="Pitch Mode is a future feature"
              aria-label="Pitch Mode, coming soon"
            >
              Pitch Mode
            </span>
            <Link
              className={`${ui.button} ${ui.primaryButton} h-11 w-[130px] whitespace-nowrap px-6 py-3 font-ui leading-4 !text-[var(--text-on-accent)]`}
              to="/request-demo"
            >
              Book a demo
            </Link>
          </div>
        </div>
      </div>
    </header>
  );
}

function HeatCell({ level, count, selected = false }) {
  const heatBackground = {
    Low: "bg-[var(--heat-low)]",
    Medium: "bg-[var(--heat-medium)]",
    High: "bg-[var(--heat-high)]",
    Critical: "bg-[var(--heat-critical)]",
  }[level];

  return (
    <div
      className={`flex min-h-12 min-w-0 flex-1 flex-col items-center justify-center rounded-md border-[3px] text-[var(--heat-text)] ${heatBackground} ${selected ? "border-text-primary" : "border-transparent"}`}
    >
      <strong className="font-display text-base leading-6">{count}</strong>
      <span className="text-[11px] leading-4">{level}</span>
    </div>
  );
}

function SeverityTag({ level, variant = "critical" }) {
  const statusBackground = {
    critical: "bg-status-critical-bg",
    medium: "bg-status-medium-bg",
    info: "bg-status-info-bg",
  }[variant];

  return (
    <span
      className={`inline-flex items-center gap-1.5 whitespace-nowrap rounded-full px-2 py-0.5 text-xs font-medium leading-4 text-text-primary ${statusBackground}`}
    >
      <img
        src={
          variant === "info"
            ? "/landing/marker-box.svg"
            : "/landing/status-shape.svg"
        }
        alt=""
      />
      {level}
    </span>
  );
}

function ImpactMap() {
  const services = [
    ["Checkout", "Payments may be delayed"],
    ["Subscription Billing", "Renewals may need retries"],
    ["Order Processing", "Confirmations may be delayed"],
  ];

  return (
    <section
      className="grid gap-4 border-t border-border-default bg-bg-page p-4 sm:p-6"
      aria-labelledby="impact-title"
    >
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
        <div className="grid gap-1">
          <h3
            id="impact-title"
            className="font-display text-xl font-medium leading-7 text-text-primary"
          >
            Impact map
          </h3>
          <p className="text-[13px] leading-5 text-text-secondary">
            Services that depend on Payment Gateway
          </p>
        </div>
        <span className="w-fit rounded border border-border-default bg-bg-accent-subtle px-2 py-1 text-xs leading-4 text-text-accent">
          Concept Demo · Sample Data
        </span>
      </div>
      <div className="flex flex-col items-center">
        <div className="grid w-full max-w-[232px] gap-1 rounded-md border border-accent-primary bg-bg-accent-subtle p-3 text-center">
          <span className="text-[11px] font-medium leading-4 text-text-accent">
            SELECTED ASSET
          </span>
          <strong className="font-display text-base leading-6 text-text-primary">
            Payment Gateway
          </strong>
        </div>
        <div className="h-3 w-px bg-accent-primary" />
        <div
          className="grid h-[13px] w-2/3 grid-cols-3 border-t border-accent-primary"
          aria-hidden="true"
        >
          <span className="mx-auto h-3 w-px bg-accent-primary" />
          <span className="mx-auto h-3 w-px bg-accent-primary" />
          <span className="mx-auto h-3 w-px bg-accent-primary" />
        </div>
        <div className="grid w-full grid-cols-1 gap-2 sm:grid-cols-3 sm:gap-4">
          {services.map(([name, effect]) => (
            <article
              className="grid min-w-0 gap-1 rounded-md border border-border-default bg-status-high-bg p-3"
              key={name}
            >
              <strong className="font-display text-base leading-6 text-text-primary">
                {name}
              </strong>
              <span className="text-xs leading-[18px] text-status-high-fg">
                {effect}
              </span>
            </article>
          ))}
        </div>
      </div>
      <div className="flex flex-col gap-3 rounded-md bg-bg-surface-raised p-3 sm:flex-row sm:items-center">
        <span className="whitespace-nowrap text-[11px] font-medium leading-4 text-text-accent">
          ILLUSTRATIVE BUSINESS IMPACT
        </span>
        <p className="text-[13px] leading-5 text-text-secondary">
          Interrupted payment flows could delay purchases, renewals, and order
          confirmations.
        </p>
      </div>
    </section>
  );
}

function ProductPreview() {
  const [scenario, setScenario] = useState("Incident detected");
  const incident = scenario === "Incident detected";

  return (
    <div className="mx-auto mt-8 w-full max-w-[var(--content-max-width)] overflow-hidden rounded-xl border border-border-strong bg-bg-surface">
      <div className="flex min-h-[38px] items-center justify-between gap-4 bg-bg-surface-raised px-4 py-2.5 text-[11px] leading-[14px] text-text-muted sm:px-5">
        <span className="font-medium text-text-secondary">
          TRUVIA / SECURITY WORKSPACE
        </span>
        <span className="text-right">Concept Demo · Sample Data</span>
      </div>
      <div className="grid gap-4 p-4 sm:p-6">
        <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-center">
          <div className="grid gap-1">
            <span className={ui.overline}>INCIDENT WALKTHROUGH</span>
            <h2 className="font-display text-2xl font-medium leading-9 text-text-primary">
              Payment Gateway
            </h2>
          </div>
          <div
            className="flex items-center gap-2"
            role="group"
            aria-label="Risk walkthrough scenario"
          >
            {["Baseline", "Incident detected"].map((item) => (
              <button
                type="button"
                key={item}
                className={`relative min-h-10 border-0 bg-transparent px-3 pb-3 pt-2 text-[13px] text-text-secondary after:absolute after:inset-x-3 after:bottom-0 after:h-[3px] after:rounded ${scenario === item ? "font-semibold text-text-primary after:bg-accent-primary" : "after:bg-transparent"}`}
                aria-pressed={scenario === item}
                onClick={() => setScenario(item)}
              >
                {item}
              </button>
            ))}
          </div>
        </div>

        <div
          className={`flex items-start gap-2.5 rounded-lg border p-3 ${incident ? "border-status-critical-fg bg-status-critical-bg" : "border-status-info-fg bg-status-info-bg"}`}
          role="status"
        >
          <img
            className="mt-0.5 shrink-0"
            src={
              incident ? "/landing/status-shape.svg" : "/landing/marker-box.svg"
            }
            alt=""
          />
          <div className="grid min-w-0 gap-0.5">
            <strong className="text-[13px] font-semibold leading-5 text-text-primary">
              {incident
                ? "Critical vulnerability detected"
                : "Before detection"}
            </strong>
            <span className="text-xs leading-[18px] text-text-secondary">
              {incident
                ? "Payment Gateway · A new finding raises the risk score and triggers a security alert."
                : "Payment Gateway · Baseline snapshot before the simulated finding appears."}
            </span>
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.08fr)_minmax(0,1fr)]">
          <section
            className="flex min-w-0 flex-col items-start gap-3 rounded-lg border border-border-default bg-bg-page p-4"
            aria-label="Organisation risk score"
          >
            <div className="flex min-h-[110px] w-full flex-col items-start gap-0.5 rounded-xl border border-border-default bg-bg-surface px-4 py-3.5">
              <span className="text-xs leading-[18px] text-text-secondary">
                Organisation risk score
              </span>
              <strong className="font-display text-[28px] font-bold leading-9 text-text-primary">
                {incident ? "81 / 100" : "68 / 100"}
              </strong>
              <small className="inline-flex items-center gap-1.5 text-xs leading-[18px] text-text-secondary">
                <img
                  className="shrink-0"
                  src={
                    incident
                      ? "/landing/trend-up.svg"
                      : "/landing/marker-box.svg"
                  }
                  alt=""
                />
                {incident
                  ? "Up 13 from 68 · higher risk"
                  : "Baseline · before detection"}
              </small>
            </div>
            <div className="flex w-full items-center gap-2 text-xs text-text-secondary">
              <SeverityTag
                level={incident ? "Critical" : "Info"}
                variant={incident ? "critical" : "info"}
              />
              <span>{incident ? "New finding" : "No new alert"}</span>
            </div>
          </section>

          <section
            className="flex min-w-0 flex-col items-start gap-3 rounded-lg border border-border-default bg-bg-page p-4"
            aria-label="Sample risk heatmap"
          >
            <h3 className="font-display text-base font-bold leading-6 text-text-primary">
              Risk Heatmap
            </h3>
            <p className="text-xs leading-[18px] text-text-secondary">
              Likelihood × impact · sample counts
            </p>
            <div className="flex w-full gap-1.5">
              <HeatCell level="Medium" count="3" />
              <HeatCell level="High" count="2" />
              <HeatCell
                level="Critical"
                count={incident ? "2" : "1"}
                selected={incident}
              />
            </div>
            <div className="flex w-full gap-1.5">
              <HeatCell level="Low" count="4" />
              <HeatCell level="Medium" count="2" />
              <HeatCell level="High" count="1" />
            </div>
            <span className="text-xs leading-[18px] text-status-critical-fg">
              {incident
                ? "Outlined: Payment Gateway risk bucket"
                : "No incident bucket selected"}
            </span>
          </section>

          <section className="flex min-w-0 flex-col items-start gap-3 rounded-lg border border-border-default bg-bg-page p-4 md:col-span-2 lg:col-span-1">
            <h3 className="font-display text-base font-bold leading-6 text-text-primary">
              TRUVIA AI Advisor
            </h3>
            <span
              className={`rounded px-2 py-1 text-xs font-medium leading-4 ${incident ? "bg-bg-accent-subtle text-text-accent" : "bg-status-info-bg text-status-info-fg"}`}
            >
              {incident ? "Review required" : "Monitoring"}
            </span>
            <strong className="font-display text-xl font-medium leading-7 text-text-primary">
              {incident
                ? "Verify the finding and prioritize a patch"
                : "No recommendation yet."}
            </strong>
            <p className="text-[13px] leading-5 text-text-secondary">
              {incident
                ? "Confirm the affected version with the service owner before taking action."
                : "A recommendation appears when the simulated finding is detected."}
            </p>
          </section>
        </div>
      </div>
      <ImpactMap />
    </div>
  );
}

function SectionHeading({ eyebrow, title, lead, id }) {
  return (
    <div className="mb-8 grid grid-cols-1 items-end gap-5 md:mb-12 md:grid-cols-[minmax(0,650px)_minmax(0,1fr)] md:gap-12">
      <div className="grid gap-4">
        <p className={ui.overline}>{eyebrow}</p>
        <h2 className={ui.sectionTitle} id={id}>
          {title}
        </h2>
      </div>
      {lead && (
        <p className="text-base leading-6 text-text-secondary md:text-[17px] md:leading-7">
          {lead}
        </p>
      )}
    </div>
  );
}

function AiAdvisorSpotlight() {
  const [decision, setDecision] = useState("");

  const decisions = {
    Accept:
      "Marked for IT/Security review. The team must implement the control and register it in TRUVIA.",
    Modify:
      "This sample recommendation is ready for the team to review and edit before approval.",
    Reject:
      "This sample recommendation was declined. No control was implemented.",
  };

  return (
    <section className={`${ui.section} pb-16`} aria-labelledby="ai-title">
      <div
        className={`${ui.container} grid items-center gap-8 md:grid-cols-[minmax(0,508px)_minmax(0,1fr)] md:gap-x-12`}
      >
        <div className="grid gap-6">
          <p className={ui.overline}>03 / HUMAN-LED. AI-ASSISTED.</p>
          <h2 className={ui.sectionTitle} id="ai-title">
            AI recommends.
            <br />
            Your team implements.
          </h2>
          <p className="text-base leading-6 text-text-secondary md:text-[17px]">
            TRUVIA assesses the risk. The AI Advisor suggests security controls
            and explains why they could help. Your team decides what to
            implement and makes the changes in its own systems.
          </p>
          <ul className="grid gap-4">
            <li className="flex gap-3 text-[15px] font-semibold leading-[21px] text-text-primary before:text-lg before:leading-[25px] before:text-text-accent before:content-['—']">
              A clear rationale for every suggested control
            </li>
            <li className="flex gap-3 text-[15px] font-semibold leading-[21px] text-text-primary before:text-lg before:leading-[25px] before:text-text-accent before:content-['—']">
              Implementation stays with IT / Security
            </li>
            <li className="flex gap-3 text-[15px] font-semibold leading-[21px] text-text-primary before:text-lg before:leading-[25px] before:text-text-accent before:content-['—']">
              Reassessment follows control registration
            </li>
          </ul>
        </div>

        <article
          className={`${ui.card} grid min-w-0 gap-4 p-4 sm:p-6`}
          aria-label="Illustrative AI recommendation"
        >
          <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-center">
            <span className={ui.overline}>AI ADVISOR / RISK TREATMENT</span>
            <span className="text-xs leading-[18px] text-text-secondary">
              Concept Demo · Sample Data
            </span>
          </div>
          <span className="w-fit rounded-md border border-accent-primary bg-bg-accent-subtle px-2 py-1 text-xs leading-4 text-text-accent">
            AI-generated, requires human review
          </span>
          <h3 className="font-display text-xl font-medium leading-7 text-text-primary sm:text-2xl">
            Suggested controls for Payment Gateway
          </h3>
          <div className="grid gap-1.5 rounded-md border border-border-default bg-bg-page p-4">
            <strong className="text-[11px] font-medium leading-4 text-text-accent">
              PATCH THE AFFECTED COMPONENT
            </strong>
            <p className="text-[13px] leading-5 text-text-secondary">
              A vendor security update addresses the known vulnerability on the
              affected component.
            </p>
          </div>
          <div className="grid gap-1.5 rounded-md border border-border-default bg-bg-page p-4">
            <strong className="text-[11px] font-medium leading-4 text-text-accent">
              RESTRICT ADMINISTRATIVE ACCESS
            </strong>
            <p className="text-[13px] leading-5 text-text-secondary">
              Limiting management access to approved operators reduces exposure
              while the team schedules the update.
            </p>
          </div>
          <div
            className="flex flex-wrap items-center gap-2"
            aria-label="Sample recommendation decisions"
          >
            {["Accept", "Modify", "Reject"].map((action) => (
              <button
                type="button"
                key={action}
                className={`min-h-9 rounded-lg border px-4 text-[13px] font-semibold transition ${action === "Accept" ? "border-transparent bg-accent-primary text-[var(--text-on-accent)] hover:bg-accent-hover" : action === "Modify" ? "border-border-input bg-bg-surface text-text-primary hover:border-accent-primary hover:bg-bg-hover" : "border-transparent text-text-accent hover:bg-bg-accent-subtle"} ${decision === action ? "ring-2 ring-[var(--accent-focus-ring)] ring-offset-2 ring-offset-bg-surface" : ""}`}
                aria-pressed={decision === action}
                onClick={() => setDecision(action)}
              >
                {action}
              </button>
            ))}
          </div>
          <p className="text-[13px] leading-5 text-text-secondary">
            Accepting a recommendation does not implement the security control.
            The responsible IT/Security team must implement it in the actual
            system and register it in TRUVIA.
          </p>
          {decision && (
            <p
              className="rounded-md bg-bg-accent-subtle p-3 text-xs leading-[18px] text-text-secondary"
              role="status"
            >
              {decisions[decision]}
            </p>
          )}
          <div className="grid gap-0.5 rounded-md bg-bg-accent-subtle p-3 text-xs leading-[18px] text-text-secondary">
            <strong className="text-[13px] leading-5 text-text-accent">
              Recommendation decisions
            </strong>
            <span>
              Accept: Approve for IT/Security to review and implement.
            </span>
            <span>Modify: Edit the recommendation before approving it.</span>
            <span>Reject: Decline the recommendation.</span>
          </div>
        </article>

        <section
          className={`${ui.card} grid gap-5 p-4 md:col-span-2 sm:p-6`}
          aria-labelledby="treatment-title"
        >
          <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-center">
            <div className="grid gap-1">
              <p className={ui.overline}>RISK TREATMENT WORKFLOW</p>
              <h3 className="font-display text-xl font-medium leading-7 text-text-primary sm:text-2xl">
                From recommendation to reassessment
              </h3>
            </div>
            <span className="text-xs leading-[18px] text-text-secondary">
              Concept Demo · Sample Data
            </span>
          </div>
          <ol className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
            {treatmentSteps.map((step) => (
              <li
                className={`flex min-w-0 flex-col items-start gap-2 rounded-md border border-border-default p-4 ${step.owner.startsWith("03") ? "bg-bg-accent-subtle" : "bg-bg-page"}`}
                key={step.owner}
              >
                <span className={ui.overline}>{step.owner}</span>
                <strong className="font-display text-base font-bold leading-6 text-text-primary">
                  {step.title}
                </strong>
                <p className="text-[13px] leading-5 text-text-secondary">
                  {step.description}
                </p>
              </li>
            ))}
          </ol>
          <div className="flex flex-col gap-4 rounded-md bg-bg-surface-raised p-4 sm:flex-row sm:flex-wrap sm:items-center">
            <div className="flex items-center gap-2">
              <SeverityTag level="Critical" variant="critical" />
              <span className="text-text-secondary" aria-hidden="true">
                →
              </span>
              <SeverityTag level="Medium" variant="medium" />
            </div>
            <div className="min-w-0 flex-1">
              <span className={ui.overline}>ILLUSTRATIVE REASSESSMENT</span>
              <p className="mt-1 text-[13px] leading-5 text-text-secondary">
                In this example, the risk drops to Medium only after the team
                implements effective controls and records them in TRUVIA.
              </p>
            </div>
          </div>
        </section>
      </div>
    </section>
  );
}

function RolePreviews() {
  const [role, setRole] = useState("SOC Analyst");
  const tabListRef = useRef(null);
  const tabRefs = useRef({});
  const [underline, setUnderline] = useState(null);
  const details = roles[role];

  useLayoutEffect(() => {
    const updateUnderline = () => {
      const tabList = tabListRef.current;
      const activeTab = tabRefs.current[role];
      if (!tabList || !activeTab) return;

      const tabListRect = tabList.getBoundingClientRect();
      const activeTabRect = activeTab.getBoundingClientRect();
      const left =
        activeTabRect.left - tabListRect.left + tabList.scrollLeft + 8;
      const top =
        activeTabRect.top - tabListRect.top + activeTabRect.height - 3;
      setUnderline({
        width: Math.max(0, activeTabRect.width - 16),
        transform: `translate(${left}px, ${top}px)`,
      });
    };

    updateUnderline();
    window.addEventListener("resize", updateUnderline);
    return () => window.removeEventListener("resize", updateUnderline);
  }, [role]);

  return (
    <section
      className={`${ui.section} bg-bg-page`}
      aria-labelledby="roles-title"
    >
      <div
        className={`${ui.container} grid items-center gap-7 md:grid-cols-[minmax(272px,384px)_minmax(0,1fr)] md:gap-x-12`}
      >
        <div className="grid gap-6">
          <p className={ui.overline}>TAILORED WORKFLOWS</p>
          <h2 className={ui.sectionTitle} id="roles-title">
            The right insights
            <br />
            <span className="text-text-accent">for every role.</span>
          </h2>
          <p className="text-lg leading-7 text-text-secondary">
            Enterprise role-based access control (RBAC) gives each team
            visibility into the work that matters to their role.
          </p>
        </div>
        <div className={`${ui.card} min-w-0 overflow-hidden`}>
          <div
            ref={tabListRef}
            className="relative flex min-h-9 flex-wrap items-center gap-2 bg-bg-surface-raised px-2 py-1 sm:px-4"
            role="tablist"
            aria-label="Preview product views by role"
          >
            {Object.keys(roles).map((item) => (
              <button
                ref={(element) => {
                  tabRefs.current[item] = element;
                }}
                id={`role-tab-${item.toLowerCase().replace(/\s+/g, "-")}`}
                type="button"
                role="tab"
                aria-selected={role === item}
                aria-controls="role-panel"
                key={item}
                className={`relative min-h-9 px-2 py-2 text-xs text-text-secondary sm:px-3.5 ${role === item ? "font-semibold text-text-primary" : ""}`}
                onClick={() => setRole(item)}
              >
                {item}
              </button>
            ))}
            {underline && (
              <span
                aria-hidden="true"
                className="pointer-events-none absolute left-0 top-0 h-[3px] rounded-[2px] bg-accent-primary transition-[transform,width] duration-300 ease-out"
                style={{
                  width: underline.width,
                  transform: underline.transform,
                }}
              />
            )}
          </div>
          <div
            className="grid gap-4 p-4 sm:p-6"
            id="role-panel"
            role="tabpanel"
            aria-labelledby={`role-tab-${role.toLowerCase().replace(/\s+/g, "-")}`}
          >
            <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-center">
              <div className="grid gap-1">
                <span className={ui.overline}>{details.category}</span>
                <h3 className="font-display text-xl font-medium leading-7 text-text-primary sm:text-2xl">
                  {details.title}
                </h3>
              </div>
              <span className="text-xs text-text-secondary">
                Concept Demo · Sample Data
              </span>
            </div>
            <div className="grid gap-3 sm:grid-cols-[192px_minmax(0,1fr)]">
              <div className="flex flex-col items-start gap-1 rounded-md bg-bg-accent-subtle p-4">
                <span className="text-xs leading-4 text-text-secondary">
                  {details.signalLabel}
                </span>
                <strong className="font-display text-xl font-medium leading-7 text-text-primary">
                  {details.signal}
                </strong>
                <small className="text-xs leading-[18px] text-text-accent">
                  {details.status}
                </small>
              </div>
              <div className="flex min-w-0 flex-col items-start gap-1.5 rounded-md border border-border-default bg-bg-page p-4">
                <strong className="text-[13px] font-semibold leading-5 text-text-primary">
                  {details.action}
                </strong>
                <span className={ui.overline}>{details.actionLabel}</span>
                <p className="text-xs leading-[18px] text-text-secondary">
                  {details.followup}
                </p>
              </div>
            </div>
          </div>
        </div>
        <p className="text-xs leading-[18px] text-text-secondary md:col-start-2">
          Also supports IT Managers (patch workflow sync) and Penetration
          Testers (attack path validation).
        </p>
      </div>
    </section>
  );
}

function FaqSection() {
  return (
    <section
      className={`${ui.section} bg-bg-surface`}
      id="faqs"
      aria-labelledby="faq-title"
    >
      <div
        className={`${ui.container} grid items-start gap-10 md:grid-cols-[minmax(0,400px)_minmax(0,1fr)] md:gap-12`}
      >
        <div className="grid gap-4">
          <p className={ui.overline}>05 / GOOD QUESTIONS</p>
          <h2 className={ui.sectionTitle} id="faq-title">
            Clarity starts
            <br />
            with a question.
          </h2>
          <p className="text-[17px] leading-6 text-text-secondary">
            A little more about TRUVIA and the way it supports your team.
          </p>
        </div>
        <div className="grid gap-6 md:gap-8">
          {faqs.map((faq) => (
            <details
              className="group border-t border-border-default pt-6"
              key={faq.question}
            >
              <summary className="flex cursor-pointer list-none items-center justify-between gap-4 font-display text-lg font-medium leading-6 text-text-primary marker:hidden">
                {faq.question}
                <svg
                  className="h-4 w-4 shrink-0 text-text-secondary transition-transform duration-200 group-open:rotate-180"
                  viewBox="0 0 20 20"
                  fill="none"
                  aria-hidden="true"
                >
                  <path
                    d="m5 7.5 5 5 5-5"
                    stroke="currentColor"
                    strokeWidth="1.5"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                  />
                </svg>
              </summary>
              <p className="mt-3 text-[15px] leading-[21px] text-text-secondary">
                {faq.answer}
              </p>
            </details>
          ))}
        </div>
      </div>
    </section>
  );
}

function LandingFooter() {
  return (
    <footer className="bg-bg-sidebar py-10 sm:py-12">
      <div className="mx-auto w-[calc(100%_-_2rem)] max-w-[1120px] lg:w-4/5">
        <div className="grid grid-cols-2 gap-8 pb-8 md:grid-cols-[minmax(260px,1fr)_repeat(3,auto)] md:gap-12 md:pb-12">
          <div className="col-span-2 md:col-span-1">
            <a
              className="inline-flex items-center text-text-accent [&_.logo__word]:font-bold [&_.logo__word]:text-text-primary"
              href="#top"
              aria-label="TRUVIA home"
            >
              <Logo size={36} />
            </a>
            <p className="mt-4 text-base leading-[22px] text-text-secondary">
              A connected view of cyber risk.
              <br />A confident next step.
            </p>
          </div>
          <div className="flex min-w-0 flex-col items-start gap-4">
            <strong className="text-[11px] font-medium leading-[15px] text-text-muted">
              PLATFORM
            </strong>
            <a className={ui.footerLink} href="#platform">
              Assets & risks
            </a>
            <a className={ui.footerLink} href="#platform">
              Vulnerabilities & incidents
            </a>
            <a className={ui.footerLink} href="#ai-title">
              AI advisor
            </a>
          </div>
          <div className="flex min-w-0 flex-col items-start gap-4">
            <strong className="text-[11px] font-medium leading-[15px] text-text-muted">
              GOVERNANCE
            </strong>
            <a className={ui.footerLink} href="#compliance">
              Compliance
            </a>
            <a className={ui.footerLink} href="#how-it-works">
              Reports & workflows
            </a>
            <a className={ui.footerLink} href="#roles-title">
              Role-based dashboards
            </a>
          </div>
          <div className="flex min-w-0 flex-col items-start gap-4">
            <strong className="text-[11px] font-medium leading-[15px] text-text-muted">
              EXPLORE
            </strong>
            <a className={ui.footerLink} href="#how-it-works">
              How it works
            </a>
            <a className={ui.footerLink} href="#faqs">
              FAQs
            </a>
            <Link className={ui.footerLink} to="/request-demo">
              Book a demo
            </Link>
          </div>
        </div>
        <div className="flex flex-col gap-2 border-t border-[var(--border-sidebar)] pt-6 text-xs leading-[17px] text-text-muted sm:flex-row sm:justify-between sm:gap-6">
          <span>TRUVIA · Graduation project</span>
          <span>Product previews contain fictional sample data.</span>
        </div>
      </div>
    </footer>
  );
}

export default function LandingPage() {
  return (
    <div
      className="min-h-screen overflow-x-clip bg-bg-page font-ui text-text-primary"
      id="top"
    >
      <LandingHeader />
      <main>
        <section
          className="py-14 pb-12 sm:py-16 md:pb-16"
          aria-labelledby="landing-title"
        >
          <div className={ui.container}>
            <div className="mx-auto flex w-full max-w-[1056px] flex-col items-center gap-5 text-center sm:gap-6">
              <span className="rounded-full bg-bg-accent-subtle px-4 py-2 text-xs font-medium leading-[15px] text-text-accent">
                CYBER RISK. CONNECTED.
              </span>
              <h1
                className="font-display text-[clamp(2.5rem,5vw,4rem)] font-bold leading-[1.12] tracking-[-0.04em] text-text-primary"
                id="landing-title"
              >
                See the risk.
                <br />
                <span className="text-text-accent">Know your next move.</span>
              </h1>
              <p className="text-base leading-6 text-text-secondary md:text-[17px] md:leading-7">
                Bring assets, vulnerabilities and compliance into one clear
                view.
                <br className="hidden sm:block" />
                Turn security complexity into focused, human-led action.
              </p>
              <div className="flex w-full flex-col justify-center gap-2.5 sm:w-auto sm:flex-row sm:gap-4">
                <Link
                  className={`${ui.button} ${ui.primaryButton} hover:no-underline`}
                  to="/request-demo"
                >
                  Book a demo
                </Link>
                <a
                  className={`${ui.button} ${ui.outlineButton}`}
                  href="#platform"
                >
                  Explore the platform
                </a>
              </div>
              <span className="text-[11px] font-medium leading-[14px] text-text-muted">
                FOR SECURITY TEAMS, GRC ANALYSTS &amp; DECISION-MAKERS
              </span>
            </div>
            <ProductPreview />
          </div>
        </section>

        <div
          className="border-y border-border-default bg-bg-surface"
          aria-label="Supported frameworks"
        >
          <div
            className={`${ui.container} flex min-h-[72px] flex-wrap items-center justify-start gap-3 py-4 sm:justify-between sm:gap-6`}
          >
            <span className="w-full text-xs text-text-secondary sm:w-auto">
              BUILT FOR PRACTICAL RISK AND COMPLIANCE WORK
            </span>
            <strong className="font-display text-base font-medium text-text-primary sm:text-lg">
              ISO/IEC 27001:2022
            </strong>
            <strong className="font-display text-base font-medium text-text-primary sm:text-lg">
              PCI DSS v4.0
            </strong>
          </div>
        </div>

        <section
          className={ui.section}
          id="platform"
          aria-labelledby="platform-title"
        >
          <div className={ui.container}>
            <SectionHeading
              eyebrow="01 / THE PLATFORM"
              title={
                <>
                  Less fragmentation.
                  <br />
                  More clarity.
                </>
              }
              lead="Connect the work of security and governance. Keep risks, owners and next steps in the same conversation."
              id="platform-title"
            />
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3 lg:gap-6">
              {capabilities.map((item) => (
                <article
                  className={`${ui.card} min-h-0 p-5 sm:min-h-[200px] sm:p-6`}
                  key={item.title}
                >
                  <h3 className="mb-3 font-display text-lg font-medium leading-7 text-text-primary">
                    {item.title}
                  </h3>
                  <p className="text-[15px] leading-6 text-text-secondary">
                    {item.description}
                  </p>
                </article>
              ))}
            </div>
          </div>
        </section>

        <section
          className={`${ui.section} bg-bg-surface`}
          id="how-it-works"
          aria-labelledby="how-title"
        >
          <div className={ui.container}>
            <p className={ui.overline}>02 / HOW IT WORKS</p>
            <h2
              className={`${ui.sectionTitle} mt-4 text-3xl md:text-4xl`}
              id="how-title"
            >
              From scattered signals to a clear plan.
            </h2>
            <div className="mt-8 grid grid-cols-1 gap-8 md:mt-12 md:grid-cols-3 md:gap-10">
              {workflowSteps.map((step) => (
                <article key={step.number}>
                  <span className="font-display text-4xl font-bold leading-[56px] text-text-accent">
                    {step.number}
                  </span>
                  <h3 className="my-3 font-display text-xl font-medium leading-7 text-text-primary">
                    {step.title}
                  </h3>
                  <p className="text-[15px] leading-6 text-text-secondary">
                    {step.description}
                  </p>
                </article>
              ))}
            </div>
          </div>
        </section>

        <AiAdvisorSpotlight />

        <section
          className={`${ui.section} bg-bg-surface`}
          id="compliance"
          aria-labelledby="compliance-title"
        >
          <div className={ui.container}>
            <SectionHeading
              eyebrow="04 / COMPLIANCE, IN CONTEXT"
              title={
                <>
                  Make readiness
                  <br />
                  part of the everyday.
                </>
              }
              lead="Keep your controls, evidence and responsibilities connected. See what needs attention before the next review."
              id="compliance-title"
            />
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2 md:gap-6">
              <article
                className={`${ui.card} grid min-h-0 content-start gap-4 p-6 sm:min-h-[240px] sm:p-8`}
              >
                <h3 className="font-display text-2xl font-medium leading-8 text-text-accent">
                  ISO/IEC 27001:2022
                </h3>
                <p className="text-[15px] leading-6 text-text-secondary">
                  Information security management
                </p>
                <p className="text-[15px] leading-6 text-text-secondary">
                  Organise controls and supporting evidence in one workspace.
                  Track ownership and follow your compliance progress.
                </p>
              </article>
              <article
                className={`${ui.card} grid min-h-0 content-start gap-4 p-6 sm:min-h-[240px] sm:p-8`}
              >
                <h3 className="font-display text-2xl font-medium leading-8 text-text-accent">
                  PCI DSS v4.0
                </h3>
                <p className="text-[15px] leading-6 text-text-secondary">
                  Payment card data security
                </p>
                <p className="text-[15px] leading-6 text-text-secondary">
                  Keep payment-security requirements visible. Connect control
                  evidence with the people responsible for follow-through.
                </p>
              </article>
            </div>
            <p className="mt-6 text-xs leading-[17px] text-text-muted md:mt-12">
              Framework support does not constitute certification.
            </p>
          </div>
        </section>

        <RolePreviews />
        <FaqSection />

        <section
          className="px-0 pb-24 pt-8"
          id="demo"
          aria-labelledby="demo-title"
        >
          <div className="mx-auto w-[calc(100%_-_2rem)] max-w-[1120px] lg:w-4/5">
            <div
              className={`${ui.card} grid justify-items-center gap-5 !border-[color-mix(in_srgb,var(--border-default)_50%,var(--bg-accent-subtle))] !bg-bg-accent-subtle p-6 text-center sm:gap-6 sm:p-10 md:p-12`}
            >
              <p className={ui.overline}>
                ONE WORKSPACE. A CLEARER WAY FORWARD.
              </p>
              <h2
                className="font-display text-3xl font-bold leading-tight tracking-tight text-text-primary sm:text-4xl md:text-[2.75rem]"
                id="demo-title"
              >
                Your next security decision
                <br className="hidden sm:block" />
                starts with a clearer view.
              </h2>
              <p className="text-base leading-6 text-text-secondary md:text-[17px]">
                See how TRUVIA brings risk, compliance and your team together.
              </p>
              <div className="flex w-full flex-col justify-center gap-2.5 sm:w-auto sm:flex-row sm:gap-4">
                <Link
                  className={`${ui.button} ${ui.primaryButton} hover:no-underline`}
                  to="/request-demo"
                >
                  Book a demo
                </Link>
                <a
                  className={`${ui.button} ${ui.outlineButton}`}
                  href="#platform"
                >
                  Explore the platform
                </a>
              </div>
            </div>
          </div>
        </section>
      </main>
      <LandingFooter />
    </div>
  );
}
