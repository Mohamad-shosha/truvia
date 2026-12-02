/* FAQ entries. Answers describe how TRUVIA works today (and say plainly what is still on the roadmap). */
const Code = ({ children }) => <code className="s-code">{children}</code>;

export const FAQ = [
  {
    id: 'scores',
    q: 'How do I calculate Inherent vs Residual Risk scores?',
    text: 'inherent residual likelihood impact score formula band low medium high critical',
    a: (
      <>
        <p>
          Inherent risk is calculated directly as: <Code>Likelihood (1–5) × Impact (1–5)</Code> before existing security controls are applied.
        </p>
        <p>
          Residual risk is the same calculation after accounting for your implemented controls: <Code>Residual Likelihood × Residual Impact</Code>. It can
          never be higher than the inherent score. Both scores fall into the bands Low (1–4), Medium (5–9), High (10–15) and Critical (16–25).
        </p>
      </>
    ),
  },
  {
    id: 'export',
    q: 'How do I export the comprehensive Risk Register to Excel/CSV?',
    text: 'export csv excel download register spreadsheet',
    a: (
      <p>
        Open <strong>Risks</strong> and choose <strong>Export CSV</strong>, or use <strong>Export</strong> on the dashboard. The file contains every risk
        with its code, category, business service, owner, inherent and residual scores and levels, treatment, status and dates, and opens directly in
        Excel.
      </p>
    ),
  },
  {
    id: 'scanners',
    q: 'Can I integrate automated vulnerability scans (Nessus, Qualys, GitHub)?',
    text: 'nessus qualys github scanner integration import vulnerability pentest',
    a: (
      <p>
        Not yet. Scanner and pentest-report ingestion arrives with the <strong>Vulnerabilities &amp; Pentest Findings</strong> module (Phase 3). Until then,
        record important findings as risks in the register so they are scored and tracked.
      </p>
    ),
  },
  {
    id: 'colors',
    q: 'What do the Severity and Appetite threshold colors mean?',
    text: 'colors colours severity appetite threshold heat map green yellow orange red',
    a: (
      <p>
        Colours always follow the score band: green = Low, yellow = Medium, orange = High and red = Critical, on badges and in the 5×5 heat map. Every
        colour is paired with its label, so it is never the only cue. Configurable risk-appetite thresholds are on the roadmap; today the bands are fixed.
      </p>
    ),
  },
  {
    id: 'remediation',
    q: 'How do I assign remediation tasks and target dates to team members?',
    text: 'remediation task assign owner due date target team treatment',
    a: (
      <p>
        Each risk has an <strong>owner</strong> and a <strong>treatment</strong> (Mitigate, Accept, Transfer or Avoid) that you set when creating or
        editing it. Dedicated remediation tasks with assignees and target dates arrive with the Remediation &amp; CAP module.
      </p>
    ),
  },
  {
    id: 'ai',
    q: 'How is AI used in automated threat detection and mitigation suggestions?',
    text: 'ai artificial intelligence threat detection mitigation suggestions playbook',
    a: (
      <p>
        AI TRUVIA is planned for Phase 7: it will propose remediation playbooks for your top risks and highlight likely attack paths. No AI processing runs
        on your data today.
      </p>
    ),
  },
  {
    id: 'password',
    q: 'I forgot my password. How do I get back in?',
    text: 'password forgot reset locked out sign in',
    a: (
      <p>
        Ask your company administrator to reset it. You will be signed out everywhere, and after signing in with the temporary password you can choose
        your own under <strong>Settings</strong>.
      </p>
    ),
  },
];
