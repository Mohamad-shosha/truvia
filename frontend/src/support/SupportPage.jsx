import { useCallback, useEffect, useMemo, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { allTickets, createTicket, downloadAttachment, getSupportInfo, myTickets, replyToTicket, setTicketStatus } from './supportApi';
import { FAQ } from './faq';
import ChatPanel from './ChatPanel';
import EmailModal from './EmailModal';
import { ChatIcon, ChevronIcon, ClipIcon, HelpIcon, MailIcon, PhoneIcon, SearchIcon, SendIcon, TicketIcon } from './icons';
import { firstName } from '../utils/format';

const STATUS_LABEL = { OPEN: 'Open', ANSWERED: 'Answered', CLOSED: 'Closed' };
const CHANNEL_LABEL = { TICKET: 'Ticket', EMAIL: 'Email', CHAT: 'Live chat' };

function when(iso) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(iso));
}

/** One ticket with its conversation, attachments and a reply box (and status control for the support team). */
function TicketThread({ ticket, staffView, onChange }) {
  const [open, setOpen] = useState(false);
  const [reply, setReply] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function send(e) {
    e.preventDefault();
    if (!reply.trim()) return;
    setBusy(true);
    setError('');
    try {
      onChange(await replyToTicket(ticket.id, reply.trim()));
      setReply('');
    } catch (err) {
      setError(err.message || 'Reply could not be sent.');
    } finally {
      setBusy(false);
    }
  }

  async function changeStatus(status) {
    try {
      onChange(await setTicketStatus(ticket.id, status));
    } catch (err) {
      setError(err.message || 'Status could not be changed.');
    }
  }

  return (
    <li className={`s-ticket${open ? ' is-open' : ''}`}>
      <button type="button" className="s-ticket__head" aria-expanded={open} onClick={() => setOpen((o) => !o)}>
        <span className="s-ticket__id">#{ticket.id}</span>
        <span className="s-ticket__subject">
          <strong>{ticket.subject}</strong>
          <small>
            {CHANNEL_LABEL[ticket.channel]} · {staffView ? `${ticket.requesterName} (${ticket.requesterEmail}) · ` : ''}updated {when(ticket.updatedAt)}
          </small>
        </span>
        <span className={`s-status s-status--${ticket.status.toLowerCase()}`}>{STATUS_LABEL[ticket.status]}</span>
        <ChevronIcon className="s-chev" />
      </button>
      {open && (
        <div className="s-ticket__body">
          <ol className="s-thread">
            {ticket.messages.map((m) => (
              <li key={m.id} className={m.staff ? 'is-staff' : ''}>
                <span className="s-thread__who">
                  {m.authorName}
                  {m.staff ? ' · Support' : ''} <time>{when(m.createdAt)}</time>
                </span>
                <p>{m.body}</p>
              </li>
            ))}
          </ol>
          {ticket.attachments.length > 0 && (
            <ul className="s-files s-files--links">
              {ticket.attachments.map((a) => (
                <li key={a.id}>
                  <button type="button" className="s-link" onClick={() => downloadAttachment(a)}>
                    <ClipIcon width={14} height={14} /> {a.filename}
                  </button>
                </li>
              ))}
            </ul>
          )}
          <form className="s-reply" onSubmit={send}>
            <input className="s-input" placeholder={staffView ? 'Reply as support…' : 'Add a reply…'} aria-label={`Reply to ticket ${ticket.id}`} value={reply} onChange={(e) => setReply(e.target.value)} maxLength={5000} />
            <button type="submit" className="s-btn s-btn--primary" disabled={busy || !reply.trim()}>
              <SendIcon width={16} height={16} /> Send
            </button>
            {staffView && (
              <select className="s-input s-select" aria-label={`Status of ticket ${ticket.id}`} value={ticket.status} onChange={(e) => changeStatus(e.target.value)}>
                {Object.keys(STATUS_LABEL).map((s) => (
                  <option key={s} value={s}>
                    {STATUS_LABEL[s]}
                  </option>
                ))}
              </select>
            )}
          </form>
          {error && <p className="s-error">{error}</p>}
        </div>
      )}
    </li>
  );
}

export default function SupportPage() {
  const { user, hasRole } = useAuth();
  const isAdmin = hasRole('ROLE_ADMIN');
  const [info, setInfo] = useState({ email: 'support@truvia.com', phone: '+1 (800) 555-RISK', responseTime: '4-8 hours', ticketSla: '24h', emailDelivery: false });
  const [query, setQuery] = useState('');
  const [openFaq, setOpenFaq] = useState(FAQ[0].id);
  const [chatOpen, setChatOpen] = useState(false);
  const [emailOpen, setEmailOpen] = useState(false);
  const [ticket, setTicket] = useState({ subject: '', message: '' });
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [mine, setMine] = useState([]);
  const [inbox, setInbox] = useState([]);
  const [inboxFilter, setInboxFilter] = useState('OPEN');

  const loadMine = useCallback(() => myTickets().then(setMine).catch(() => {}), []);
  const loadInbox = useCallback(() => {
    if (isAdmin) allTickets(inboxFilter || undefined).then(setInbox).catch(() => {});
  }, [isAdmin, inboxFilter]);

  useEffect(() => {
    getSupportInfo().then(setInfo).catch(() => {});
    loadMine();
  }, [loadMine]);
  useEffect(() => {
    loadInbox();
  }, [loadInbox]);

  const faqs = useMemo(() => {
    const q = query.trim().toLowerCase();
    return FAQ.filter((f) => !q || f.q.toLowerCase().includes(q) || f.text.includes(q));
  }, [query]);

  async function submitTicket(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    if (ticket.subject.trim().length < 3) return setError('Subject must be at least 3 characters.');
    if (!ticket.message.trim()) return setError('Message is required.');
    setBusy(true);
    try {
      const t = await createTicket({ subject: ticket.subject.trim(), message: ticket.message.trim(), channel: 'TICKET' });
      setNotice(`Ticket #${t.id} submitted. We'll respond within ${info.ticketSla}.`);
      setTicket({ subject: '', message: '' });
      loadMine();
      loadInbox();
    } catch (err) {
      setError(err.message || 'The ticket could not be submitted.');
    } finally {
      setBusy(false);
    }
  }

  const replace = (list, t) => list.map((x) => (x.id === t.id ? t : x));

  return (
    <section className="a-page s-page" aria-labelledby="support-title">
      <header className="a-head">
        <div>
          <h1 id="support-title">Support Center</h1>
          <p style={{ maxWidth: 'none' }}>Get help, explore cybersecurity guides, and find answers to your questions.</p>
        </div>
      </header>

      {notice && (
        <div className="a-alert" role="status">
          {notice}
        </div>
      )}

      <div className="s-contacts">
        <div className="a-card s-contact">
          <span className="s-tile s-tile--chat">
            <ChatIcon />
          </span>
          <div>
            <h2>Live Chat</h2>
            <p>Chat with our active threat response &amp; engineering team</p>
          </div>
          <button type="button" className="s-btn" onClick={() => setChatOpen(true)}>
            Start Chat
          </button>
        </div>
        <div className="a-card s-contact">
          <span className="s-tile s-tile--email">
            <MailIcon />
          </span>
          <div>
            <h2>Email Support</h2>
            <p>{info.email}</p>
          </div>
          <button type="button" className="s-btn" onClick={() => setEmailOpen(true)}>
            Send Email
          </button>
        </div>
        <div className="a-card s-contact">
          <span className="s-tile s-tile--phone">
            <PhoneIcon />
          </span>
          <div>
            <h2>Critical Phone Line</h2>
            <p>
              <a href={`tel:${info.phone.replace(/[^+\dA-Z]/gi, '')}`} className="s-plain-link">
                {info.phone}
              </a>
            </p>
          </div>
        </div>
      </div>

      <div className="s-grid">
        <section className="a-card s-faq" aria-labelledby="faq-title">
          <header className="s-card-head">
            <span className="s-tile s-tile--faq">
              <HelpIcon />
            </span>
            <div>
              <h2 id="faq-title">Frequently Asked Questions</h2>
              <p>Find quick answers to common cybersecurity risk management questions</p>
            </div>
          </header>
          <div className="s-search">
            <SearchIcon width={18} height={18} />
            <input type="search" placeholder="Search FAQs & Security Docs..." aria-label="Search FAQs" value={query} onChange={(e) => setQuery(e.target.value)} />
          </div>
          <ul className="s-accordion">
            {faqs.map((f) => {
              const expanded = openFaq === f.id;
              return (
                <li key={f.id} className={expanded ? 'is-open' : ''}>
                  <button type="button" aria-expanded={expanded} aria-controls={`faq-${f.id}`} onClick={() => setOpenFaq(expanded ? null : f.id)}>
                    <span>{f.q}</span>
                    <ChevronIcon className="s-chev" />
                  </button>
                  {expanded && (
                    <div id={`faq-${f.id}`} className="s-accordion__body">
                      {f.a}
                    </div>
                  )}
                </li>
              );
            })}
            {faqs.length === 0 && <li className="s-empty">No answers match “{query}”. Submit a ticket and we will help.</li>}
          </ul>
        </section>

        <section className="a-card s-ticket-form" aria-labelledby="ticket-title">
          <header className="s-card-head">
            <span className="s-tile s-tile--ticket">
              <TicketIcon />
            </span>
            <div>
              <h2 id="ticket-title">Submit a Ticket</h2>
              <p>We'll respond within {info.ticketSla}</p>
            </div>
          </header>
          <form onSubmit={submitTicket} noValidate>
            <div className="s-field">
              <label htmlFor="t-subject">Subject</label>
              <input id="t-subject" className="s-input" placeholder="Brief description of your issue" value={ticket.subject} onChange={(e) => setTicket((t) => ({ ...t, subject: e.target.value }))} maxLength={150} />
            </div>
            <div className="s-field">
              <label htmlFor="t-message">Message</label>
              <textarea id="t-message" className="s-input s-textarea s-textarea--tall" placeholder="Describe your issue in detail..." value={ticket.message} onChange={(e) => setTicket((t) => ({ ...t, message: e.target.value }))} maxLength={5000} />
            </div>
            {error && <p className="s-error" role="alert">{error}</p>}
            <button type="submit" className="s-btn s-btn--primary s-btn--block" disabled={busy}>
              <SendIcon width={18} height={18} /> {busy ? 'Submitting…' : 'Submit Ticket'}
            </button>
          </form>
          <p className="s-response">Average response time: {info.responseTime}</p>
        </section>
      </div>

      {mine.length > 0 && (
        <section className="a-card s-list" aria-labelledby="mine-title">
          <h2 id="mine-title">Your tickets</h2>
          <ul className="s-tickets">
            {mine.map((t) => (
              <TicketThread key={t.id} ticket={t} onChange={(nt) => setMine((l) => replace(l, nt))} />
            ))}
          </ul>
        </section>
      )}

      {isAdmin && (
        <section className="a-card s-list" aria-labelledby="inbox-title">
          <div className="s-list__head">
            <h2 id="inbox-title">Support inbox</h2>
            <select className="s-input s-select" aria-label="Filter tickets by status" value={inboxFilter} onChange={(e) => setInboxFilter(e.target.value)}>
              <option value="">All tickets</option>
              {Object.keys(STATUS_LABEL).map((s) => (
                <option key={s} value={s}>
                  {STATUS_LABEL[s]}
                </option>
              ))}
            </select>
          </div>
          {inbox.length === 0 ? (
            <p className="s-empty">No tickets{inboxFilter ? ` with status ${STATUS_LABEL[inboxFilter].toLowerCase()}` : ''}.</p>
          ) : (
            <ul className="s-tickets">
              {inbox.map((t) => (
                <TicketThread key={t.id} ticket={t} staffView onChange={(nt) => setInbox((l) => replace(l, nt))} />
              ))}
            </ul>
          )}
        </section>
      )}

      {chatOpen && <ChatPanel firstName={firstName(user.fullName)} onClose={() => setChatOpen(false)} />}
      {emailOpen && (
        <EmailModal
          supportEmail={info.email}
          fromEmail={user.email}
          onClose={() => setEmailOpen(false)}
          onSent={(t) => {
            setEmailOpen(false);
            setNotice(
              info.emailDelivery
                ? `Email sent to ${info.email} and logged as ticket #${t.id}. Replies appear in Your tickets.`
                : `Email logged as ticket #${t.id}. The support team will reply in Your tickets.`,
            );
            loadMine();
            loadInbox();
          }}
        />
      )}
    </section>
  );
}
