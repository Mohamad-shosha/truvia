import { useState } from 'react';
import { Toggle } from '../admin/ui';
import {
  ArrowRightIcon,
  BellIcon,
  BugIcon,
  ChatIcon,
  CheckCircleIcon,
  ClockIcon,
  DocCheckIcon,
  LaptopIcon,
  MailIcon,
  MoonIcon,
  ShieldIcon,
  SparkIcon,
  SpeakerIcon,
  TrendIcon,
  WarnIcon,
} from './icons';

const IN_APP = [
  { key: 'criticalRisk', icon: WarnIcon, tone: 'bad', title: 'Critical Risk Alerts', text: 'Receive an alert as soon as a risk reaches a Critical residual score.' },
  { key: 'newVulnerability', icon: DocCheckIcon, title: 'New Vulnerability Reports', text: 'Notify when automated scans or pentesters discover new security exposures.', soon: 'Phase 2' },
  { key: 'compliance', icon: ShieldIcon, title: 'Compliance & Audit Updates', text: 'Alerts for framework changes or completed compliance audits.', soon: 'Phase 5' },
  { key: 'aiRemediation', icon: SparkIcon, tone: 'ok', title: 'AI Remediation Ready', text: 'Notify when the AI generates a fix for a specific vulnerability.', soon: 'Phase 7' },
];
const DESKTOP = [
  { key: 'desktopPush', icon: LaptopIcon, title: 'Desktop Push Notifications', text: 'Show pop-up alerts on desktop / OS notification center.' },
  { key: 'audioCues', icon: SpeakerIcon, title: 'Audio Cues for Critical Risks', text: 'Play an audible tone when a critical risk alert arrives.' },
  { key: 'badgeCounts', icon: ChatIcon, title: 'System Tray & App Badge Counts', text: 'Display unread counts on the browser tab.' },
];
const EMAIL = [
  { key: 'weeklySummary', icon: MailIcon, title: 'Weekly Summary', text: 'Comprehensive digest of score trends, resolved items.' },
  { key: 'incidentEmail', icon: BellIcon, tone: 'bad', title: 'Immediate Incident Alerts', text: 'Instant email dispatch for perimeter breaches.' },
  { key: 'boardReport', icon: TrendIcon, title: 'Quarterly Board Report', text: 'Automated high-level executive report for leadership.' },
  { key: 'pentestDigest', icon: BugIcon, title: 'PenTest Findings Digest', text: 'Summary of newly validated attack paths and vulnerabilities.' },
];

function Row({ item, checked, onChange, note }) {
  const Icon = item.icon;
  return (
    <div className="st-row">
      <span className={`st-row__icon${item.tone ? ` st-row__icon--${item.tone}` : ''}`}>
        <Icon />
      </span>
      <div className="st-row__main">
        <strong>{item.title}</strong>
        <span>
          {item.text}
          {note ? ` ${note}` : ''}
        </span>
      </div>
      <Toggle checked={checked} onChange={onChange} label={item.title} />
    </div>
  );
}

export default function NotificationsTab({ draft, setDraft, email }) {
  const [pushNote, setPushNote] = useState('');
  const setAlert = (key) => (on) => setDraft((d) => ({ ...d, alerts: { ...d.alerts, [key]: on } }));
  const quiet = draft.quietHours;
  const setQuiet = (patch) => setDraft((d) => ({ ...d, quietHours: { ...d.quietHours, ...patch } }));

  async function setPush(on) {
    setPushNote('');
    if (on && 'Notification' in window && Notification.permission !== 'granted') {
      const result = await Notification.requestPermission().catch(() => 'denied');
      if (result !== 'granted') {
        setPushNote('Your browser blocked notifications for this site. Allow them in the site settings, then switch this on again.');
        return;
      }
    }
    if (on && !('Notification' in window)) {
      setPushNote('This browser does not support desktop notifications.');
      return;
    }
    setAlert('desktopPush')(on);
  }

  return (
    <>
      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>In-App Alerts</h2>
            <p className="st-card__sub">Real-time alerts displayed inside the TRUVIA console workspace.</p>
          </div>
        </div>
        <div className="st-rows">
          {IN_APP.map((item) => (
            <Row
              key={item.key}
              item={item}
              checked={draft.alerts[item.key]}
              onChange={setAlert(item.key)}
              note={item.soon ? `(Starts with ${item.soon}.)` : ''}
            />
          ))}
        </div>
      </div>

      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>Desktop &amp; Browser Notifications</h2>
            <p className="st-card__sub">Receive push updates and audio cues directly through your browser or OS.</p>
          </div>
        </div>
        <div className="st-rows">
          {DESKTOP.map((item) => (
            <Row
              key={item.key}
              item={item}
              checked={draft.alerts[item.key]}
              onChange={item.key === 'desktopPush' ? setPush : setAlert(item.key)}
            />
          ))}
          {pushNote && (
            <p className="st-inline-msg st-inline-msg--bad" role="alert">
              {pushNote}
            </p>
          )}
        </div>
      </div>

      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>Email Digest</h2>
            <p className="st-card__sub">
              Reports delivered to {email || 'your email address'}. Digests are sent once the reporting module (Phase 8) is live; your choices are saved now.
            </p>
          </div>
        </div>
        <div className="st-rows">
          {EMAIL.map((item) => (
            <Row key={item.key} item={item} checked={draft.alerts[item.key]} onChange={setAlert(item.key)} />
          ))}
        </div>
      </div>

      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>Quiet Hours / Do Not Disturb</h2>
            <p className="st-card__sub">Mute non-critical notifications during designated quiet hours.</p>
          </div>
        </div>
        <div className="st-quiet">
          <div className="st-quiet__head">
            <MoonIcon />
            Enable Quiet Hours
            <Toggle checked={quiet.enabled} onChange={(on) => setQuiet({ enabled: on })} label="Enable quiet hours" />
          </div>
          <div className="st-quiet__times">
            <div className="st-field">
              <label htmlFor="quiet-from">From</label>
              <div className="st-time">
                <ClockIcon />
                <input id="quiet-from" type="time" value={quiet.from} onChange={(e) => setQuiet({ from: e.target.value })} disabled={!quiet.enabled} required />
              </div>
            </div>
            <span className="st-quiet__arrow" aria-hidden="true">
              <ArrowRightIcon />
            </span>
            <div className="st-field">
              <label htmlFor="quiet-to">To</label>
              <div className="st-time">
                <ClockIcon />
                <input id="quiet-to" type="time" value={quiet.to} onChange={(e) => setQuiet({ to: e.target.value })} disabled={!quiet.enabled} required />
              </div>
            </div>
          </div>
          <div className="st-note">
            <CheckCircleIcon />
            <span>
              <b>Compliance Note:</b> Critical risk alerts will bypass quiet hours based on enterprise governance to ensure continuous SLA response.
            </span>
          </div>
        </div>
      </div>
    </>
  );
}
