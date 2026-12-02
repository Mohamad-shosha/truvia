import { useEffect, useRef, useState } from 'react';
import { ALLOWED_EXTENSIONS, MAX_FILES, MAX_TOTAL_BYTES, createTicket } from './supportApi';
import { ClipIcon, CloseIcon, MailIcon, SendIcon } from './icons';

const fmtSize = (b) => (b >= 1048576 ? `${(b / 1048576).toFixed(1)} MB` : `${Math.max(1, Math.round(b / 1024))} KB`);

/** "Email Support" dialog: logs an EMAIL ticket with optional attachments for the support team. */
export default function EmailModal({ supportEmail, fromEmail, onClose, onSent }) {
  const [subject, setSubject] = useState('');
  const [message, setMessage] = useState('');
  const [files, setFiles] = useState([]);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const fileRef = useRef(null);
  const firstRef = useRef(null);

  useEffect(() => {
    firstRef.current?.focus();
    const esc = (e) => e.key === 'Escape' && !busy && onClose();
    window.addEventListener('keydown', esc);
    return () => window.removeEventListener('keydown', esc);
  }, [busy, onClose]);

  function addFiles(list) {
    setError('');
    const next = [...files, ...Array.from(list)];
    const bad = next.find((f) => !ALLOWED_EXTENSIONS.includes((f.name.split('.').pop() || '').toLowerCase()));
    if (bad) return setError(`File type not allowed: ${bad.name}`);
    if (next.length > MAX_FILES) return setError(`Attach at most ${MAX_FILES} files.`);
    if (next.reduce((a, f) => a + f.size, 0) > MAX_TOTAL_BYTES) return setError('Attachments are limited to 25MB in total.');
    setFiles(next);
  }

  async function submit(e) {
    e.preventDefault();
    if (subject.trim().length < 3) return setError('Subject must be at least 3 characters.');
    if (!message.trim()) return setError('Message is required.');
    setBusy(true);
    setError('');
    try {
      const ticket = await createTicket({ subject: subject.trim(), message: message.trim(), channel: 'EMAIL', files });
      onSent(ticket);
    } catch (err) {
      setError(err.message || 'The email could not be sent.');
      setBusy(false);
    }
  }

  return (
    <div className="s-overlay" role="dialog" aria-modal="true" aria-labelledby="email-title">
      <form className="s-email" onSubmit={submit} noValidate>
        <header className="s-email__head">
          <span className="s-tile s-tile--email s-tile--bordered">
            <MailIcon />
          </span>
          <div>
            <h2 id="email-title">Email Support</h2>
            <p>Official ticket logging via {supportEmail}</p>
          </div>
          <button type="button" className="s-icon-close" aria-label="Close" onClick={onClose} disabled={busy}>
            <CloseIcon />
          </button>
        </header>

        <div className="s-field">
          <label htmlFor="em-to">To</label>
          <input id="em-to" className="s-input" value={supportEmail} readOnly />
        </div>
        <div className="s-field">
          <label htmlFor="em-from">From</label>
          <input id="em-from" className="s-input" value={fromEmail} readOnly />
        </div>
        <div className="s-field">
          <label htmlFor="em-subject">Subject</label>
          <input id="em-subject" ref={firstRef} className="s-input" placeholder="Inquiry regarding risk framework or connector..." value={subject} onChange={(e) => setSubject(e.target.value)} maxLength={150} />
        </div>
        <div className="s-field">
          <label htmlFor="em-message">Message</label>
          <textarea id="em-message" className="s-input s-textarea" rows={4} placeholder="Please elaborate on your request or observed issue..." value={message} onChange={(e) => setMessage(e.target.value)} maxLength={5000} />
        </div>

        <button
          type="button"
          className="s-drop"
          onClick={() => fileRef.current?.click()}
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            addFiles(e.dataTransfer.files);
          }}
        >
          <ClipIcon width={18} height={18} /> Attach log files, CSV exports, or screenshots (Max 25MB)
        </button>
        <input
          ref={fileRef}
          type="file"
          multiple
          hidden
          aria-label="Attach files"
          accept={ALLOWED_EXTENSIONS.map((x) => `.${x}`).join(',')}
          onChange={(e) => {
            addFiles(e.target.files);
            e.target.value = '';
          }}
        />
        {files.length > 0 && (
          <ul className="s-files">
            {files.map((f, i) => (
              <li key={`${f.name}-${i}`}>
                <span>
                  {f.name} <small>{fmtSize(f.size)}</small>
                </span>
                <button type="button" className="s-link" onClick={() => setFiles(files.filter((_, j) => j !== i))} aria-label={`Remove ${f.name}`}>
                  Remove
                </button>
              </li>
            ))}
          </ul>
        )}
        {error && <p className="s-error" role="alert">{error}</p>}

        <div className="s-email__actions">
          <button type="button" className="s-btn" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="submit" className="s-btn s-btn--primary" disabled={busy}>
            <SendIcon width={18} height={18} /> {busy ? 'Sending…' : 'Send Email'}
          </button>
        </div>
      </form>
    </div>
  );
}
