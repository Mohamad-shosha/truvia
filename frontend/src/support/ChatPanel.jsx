import { useCallback, useEffect, useRef, useState } from 'react';
import { getChat, sendChat } from './supportApi';
import { CloseIcon, SendIcon, SparkIcon } from './icons';

const SUGGESTED = ['Calibrate residual risk formula', 'Tenable Nessus API sync timeout'];

/**
 * Live chat with the TRUVIA support team (the "AI TRUVIA Chat" panel of the design). Messages are stored as a
 * support conversation; replies from the team appear here. Automated AI answers arrive with Phase 7.
 */
export default function ChatPanel({ firstName, onClose }) {
  const [chat, setChat] = useState(null);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const endRef = useRef(null);
  const inputRef = useRef(null);

  const load = useCallback(async () => {
    try {
      setChat(await getChat());
    } catch {
      /* keep the current thread on transient errors */
    }
  }, []);

  useEffect(() => {
    load();
    inputRef.current?.focus();
    const poll = setInterval(load, 10000);
    const esc = (e) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', esc);
    return () => {
      clearInterval(poll);
      window.removeEventListener('keydown', esc);
    };
  }, [load, onClose]);

  useEffect(() => {
    endRef.current?.scrollIntoView?.({ block: 'end' });
  }, [chat]);

  async function send(body) {
    const message = body.trim();
    if (!message || busy) return;
    setBusy(true);
    setError('');
    try {
      setChat(await sendChat(message));
      setText('');
    } catch (err) {
      setError(err.message || 'Message could not be sent.');
    } finally {
      setBusy(false);
    }
  }

  const messages = chat?.messages || [];

  return (
    <section className="s-chat" role="dialog" aria-modal="false" aria-labelledby="chat-title">
      <header className="s-chat__head">
        <span className="s-tile s-tile--outline">
          <SparkIcon width={22} height={22} />
        </span>
        <div className="s-chat__titles">
          <div className="s-chat__title-row">
            <h2 id="chat-title">AI TRUVIA Chat</h2>
            <span className="s-badge-active">Active</span>
          </div>
          <p>Cybersecurity Risk Engineering &amp; Incident Team</p>
        </div>
        <button type="button" className="s-icon-close" aria-label="Close chat" onClick={onClose}>
          <CloseIcon />
        </button>
      </header>

      <div className="s-chat__body" aria-live="polite">
        <div className="s-msg">
          <span className="s-tile s-tile--outline s-msg__avatar">
            <SparkIcon width={20} height={20} />
          </span>
          <div className="s-bubble">
            Hello {firstName}, the TRUVIA Risk Engineering &amp; Incident team is online. How can we assist you with risk assessments, scanner
            connectors, or compliance frameworks today?
          </div>
        </div>
        {messages.length === 0 && (
          <div className="s-suggested">
            <span className="s-suggested__label">SUGGESTED:</span>
            {SUGGESTED.map((s) => (
              <button key={s} type="button" className="s-chip" onClick={() => send(s)} disabled={busy}>
                {s}
              </button>
            ))}
          </div>
        )}
        {messages.map((m) =>
          m.staff ? (
            <div key={m.id} className="s-msg">
              <span className="s-tile s-tile--outline s-msg__avatar">
                <SparkIcon width={20} height={20} />
              </span>
              <div className="s-bubble">
                <span className="s-bubble__who">{m.authorName} · Support</span>
                {m.body}
              </div>
            </div>
          ) : (
            <div key={m.id} className="s-msg s-msg--mine">
              <div className="s-bubble s-bubble--mine">{m.body}</div>
            </div>
          ),
        )}
        {messages.length > 0 && !messages.some((m) => m.staff) && (
          <p className="s-chat__note">Thanks — the support team will reply here. Automated AI answers arrive with Phase 7.</p>
        )}
        {error && <p className="s-chat__error">{error}</p>}
        <span ref={endRef} />
      </div>

      <form
        className="s-chat__compose"
        onSubmit={(e) => {
          e.preventDefault();
          send(text);
        }}
      >
        <input ref={inputRef} className="s-input" placeholder="Type your inquiry..." aria-label="Type your inquiry" value={text} onChange={(e) => setText(e.target.value)} maxLength={5000} />
        <button type="submit" className="s-send" aria-label="Send message" disabled={busy || !text.trim()}>
          <SendIcon />
        </button>
      </form>
    </section>
  );
}
