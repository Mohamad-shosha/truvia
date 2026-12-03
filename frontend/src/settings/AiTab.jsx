import { Toggle } from '../admin/ui';
import { DownloadIcon, FileIcon, SparkIcon, TerminalIcon, TrashIcon, WarnIcon } from './icons';

function Row({ icon: Icon, tone, title, text, children }) {
  return (
    <div className="st-row">
      <span className={`st-row__icon${tone ? ` st-row__icon--${tone}` : ''}`}>
        <Icon />
      </span>
      <div className="st-row__main">
        <strong>{title}</strong>
        <span>{text}</span>
      </div>
      {children}
    </div>
  );
}

/** AI Assistant preferences. The assistant arrives with Phase 7; these choices are saved now and apply then. */
export default function AiTab({ draft, setDraft }) {
  const ai = draft.ai;
  const set = (patch) => setDraft((d) => ({ ...d, ai: { ...d.ai, ...patch } }));

  return (
    <>
      <div className="st-card st-card--tight">
        <div className="st-ai">
          <span className="st-ai__icon">
            <SparkIcon />
          </span>
          <div className="st-ai__main">
            <strong>AI TRUVIA Intelligence</strong>
            <span>The copilot will use your risk register and policy context to draft remediation and incident workflows. Your preferences below are saved now and apply when it launches.</span>
          </div>
          <span className="st-outline-pill">Arrives with Phase 7</span>
        </div>
      </div>

      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>Response Preferences</h2>
            <p className="st-card__sub">Customize how the AI formulates its answers for you.</p>
          </div>
        </div>
        <div className="st-grid-2">
          <div className="st-field">
            <label htmlFor="ai-length">Response Length</label>
            <select id="ai-length" className="a-select" value={ai.responseLength} onChange={(e) => set({ responseLength: e.target.value })}>
              <option value="concise">Concise</option>
              <option value="balanced">Balanced (Default)</option>
              <option value="detailed">Detailed</option>
            </select>
            <p className="st-help">Dictates output token budget and architectural depth in technical reports.</p>
          </div>
          <div className="st-field">
            <label htmlFor="ai-tone">AI Tone</label>
            <select id="ai-tone" className="a-select" value={ai.tone} onChange={(e) => set({ tone: e.target.value })}>
              <option value="professional">Professional (Formal)</option>
              <option value="friendly">Friendly (Conversational)</option>
              <option value="technical">Technical (Engineer-to-engineer)</option>
            </select>
            <p className="st-help">Calibrates compliance jargon, severity posture, and executive summary clarity.</p>
          </div>
        </div>
      </div>

      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>Interaction Settings</h2>
            <p className="st-card__sub">Control the runtime behavior and interactive presentation of the chatbot during investigations.</p>
          </div>
        </div>
        <div className="st-rows">
          <Row icon={TerminalIcon} title="Show Remediation Steps" text="Ask the AI to provide step-by-step technical fixes and CLI script commands.">
            <Toggle checked={ai.showRemediation} onChange={(on) => set({ showRemediation: on })} label="Show remediation steps" />
          </Row>
          <Row icon={DownloadIcon} title="Auto-Scroll to Latest" text="Keep the chat window scrolled to the newest messages automatically during token streaming.">
            <Toggle checked={ai.autoScroll} onChange={(on) => set({ autoScroll: on })} label="Auto-scroll to latest" />
          </Row>
        </div>
      </div>

      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>Chat History &amp; Privacy</h2>
            <p className="st-card__sub">Manage your conversation data, diagnostic logs, and automated thread summarization.</p>
          </div>
        </div>
        <div className="st-rows">
          <Row icon={FileIcon} title="Auto-Summarize Long Threads" text="Automatically generate a quick summary for long conversations to preserve token efficiency.">
            <Toggle checked={ai.autoSummarize} onChange={(on) => set({ autoSummarize: on })} label="Auto-summarize long threads" />
          </Row>
          <Row icon={WarnIcon} tone="bad" title="Ephemeral Cache & Query Records" text="Permanently delete all stored copilot dialogues and prompt query traces. Nothing is stored until the assistant launches.">
            <button type="button" className="a-btn a-btn--danger st-danger-btn" disabled title="No chat history is stored yet">
              <TrashIcon /> Clear Chat History
            </button>
          </Row>
        </div>
      </div>
    </>
  );
}
