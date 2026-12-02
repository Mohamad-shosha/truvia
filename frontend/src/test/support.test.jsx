import { describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from '../App';
import { AuthProvider } from '../context/AuthContext';
import { authService } from '../services/authService';
import { allTickets, createTicket, myTickets, replyToTicket, sendChat, setTicketStatus } from '../support/supportApi';

vi.mock('../services/authService', () => ({
  authService: { login: vi.fn(), getMe: vi.fn(), refresh: vi.fn(), logout: vi.fn(), changePassword: vi.fn() },
}));
vi.mock('../services/dashboardService', async () => (await import('./dashboardMocks')).dashboardServiceMock());
vi.mock('../services/riskService', async () => (await import('./dashboardMocks')).riskServiceMock());

const now = new Date().toISOString();
const ticket = {
  id: 7, channel: 'TICKET', subject: 'Nessus sync timeout', status: 'ANSWERED', createdAt: now, updatedAt: now,
  requesterName: 'Gina Grc', requesterEmail: 'gina@truvia.sec',
  messages: [
    { id: 1, authorName: 'Gina Grc', staff: false, body: 'Scanner stopped syncing', createdAt: now },
    { id: 2, authorName: 'Adam Ahmed', staff: true, body: 'Restart the connector', createdAt: now },
  ],
  attachments: [{ id: 3, filename: 'scan.csv', contentType: 'text/csv', sizeBytes: 10 }],
};

vi.mock('../support/supportApi', async () => {
  const actual = await vi.importActual('../support/supportApi');
  return {
    ...actual,
    getSupportInfo: vi.fn(() => Promise.resolve({ email: 'help@truvia.sec', phone: '+1 (800) 555-RISK', responseTime: '4-8 hours', ticketSla: '24h' })),
    createTicket: vi.fn(),
    myTickets: vi.fn(() => Promise.resolve([])),
    allTickets: vi.fn(() => Promise.resolve([])),
    replyToTicket: vi.fn(),
    setTicketStatus: vi.fn(),
    getChat: vi.fn(() => Promise.resolve(null)),
    sendChat: vi.fn(),
    downloadAttachment: vi.fn(),
  };
});

function renderAs(user) {
  authService.refresh.mockResolvedValue({ accessToken: 't', user });
  authService.getMe.mockResolvedValue(user);
  return render(
    <MemoryRouter initialEntries={['/support']}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
}
const grc = { id: 5, fullName: 'Gina Grc', email: 'gina@truvia.sec', roles: ['ROLE_GRC_ANALYST'] };
const admin = { id: 1, fullName: 'Adam Ahmed', email: 'adam@truvia.sec', roles: ['ROLE_ADMIN'] };

describe('support center', () => {
  it('shows contact channels from the server, the FAQ and the ticket form', async () => {
    renderAs(grc);
    expect(await screen.findByRole('heading', { name: 'Support Center' })).toBeInTheDocument();
    expect(await screen.findByText('help@truvia.sec')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '+1 (800) 555-RISK' })).toHaveAttribute('href', 'tel:+1800555RISK');
    expect(screen.getByRole('link', { name: /support center/i })).toHaveAttribute('aria-current', 'page');
    expect(screen.getByText(/Likelihood \(1–5\) × Impact \(1–5\)/)).toBeInTheDocument();
    expect(screen.getByText('Average response time: 4-8 hours')).toBeInTheDocument();
  });

  it('filters and toggles FAQ answers', async () => {
    renderAs(grc);
    const search = await screen.findByRole('searchbox', { name: 'Search FAQs' });
    await userEvent.type(search, 'nessus');
    const faq = screen.getByRole('region', { name: 'Frequently Asked Questions' });
    expect(within(faq).getAllByRole('button', { expanded: false })).toHaveLength(1);
    await userEvent.click(screen.getByRole('button', { name: /vulnerability scans/i }));
    expect(screen.getByText(/Phase 3/)).toBeInTheDocument();
    await userEvent.clear(search);
    await userEvent.type(search, 'zzz');
    expect(screen.getByText(/no answers match/i)).toBeInTheDocument();
  });

  it('submits a ticket with validation', async () => {
    createTicket.mockResolvedValue({ ...ticket, id: 9 });
    renderAs(grc);
    await userEvent.click(await screen.findByRole('button', { name: /submit ticket/i }));
    expect(screen.getByRole('alert')).toHaveTextContent(/at least 3 characters/i);
    await userEvent.type(screen.getByLabelText('Subject'), 'Heat map empty');
    await userEvent.type(screen.getByLabelText('Message'), 'No cells after import');
    await userEvent.click(screen.getByRole('button', { name: /submit ticket/i }));
    expect(createTicket).toHaveBeenCalledWith({ subject: 'Heat map empty', message: 'No cells after import', channel: 'TICKET' });
    expect(await screen.findByText(/ticket #9 submitted/i)).toBeInTheDocument();
    expect(myTickets).toHaveBeenCalledTimes(2);
  });

  it('logs an email with attachments and rejects disallowed files', async () => {
    createTicket.mockResolvedValue({ ...ticket, id: 11, channel: 'EMAIL' });
    renderAs(grc);
    await userEvent.click(await screen.findByRole('button', { name: 'Send Email' }));
    const dialog = screen.getByRole('dialog', { name: 'Email Support' });
    expect(within(dialog).getByLabelText('To')).toHaveValue('help@truvia.sec');
    expect(within(dialog).getByLabelText('From')).toHaveValue('gina@truvia.sec');
    const input = within(dialog).getByLabelText('Attach files');
    await userEvent.upload(input, new File(['x'], 'run.exe', { type: 'application/octet-stream' }), { applyAccept: false });
    expect(within(dialog).getByRole('alert')).toHaveTextContent('File type not allowed: run.exe');
    const csv = new File(['a,b'], 'scan.csv', { type: 'text/csv' });
    await userEvent.upload(input, csv);
    expect(within(dialog).getByText('scan.csv')).toBeInTheDocument();
    await userEvent.type(within(dialog).getByLabelText('Subject'), 'Connector question');
    await userEvent.type(within(dialog).getByLabelText('Message'), 'Details here');
    await userEvent.click(within(dialog).getByRole('button', { name: /send email/i }));
    expect(createTicket).toHaveBeenCalledWith(expect.objectContaining({ channel: 'EMAIL', subject: 'Connector question', files: [csv] }));
    expect(await screen.findByText(/email logged as ticket #11/i)).toBeInTheDocument();
  });

  it('opens live chat, greets the user and sends a suggested message', async () => {
    sendChat.mockResolvedValue({ ...ticket, channel: 'CHAT', messages: [{ id: 5, authorName: 'Gina Grc', staff: false, body: 'Calibrate residual risk formula', createdAt: now }] });
    renderAs(grc);
    await userEvent.click(await screen.findByRole('button', { name: 'Start Chat' }));
    const chat = screen.getByRole('dialog', { name: 'AI TRUVIA Chat' });
    expect(within(chat).getByText(/Hello Gina/)).toBeInTheDocument();
    await userEvent.click(within(chat).getByRole('button', { name: 'Calibrate residual risk formula' }));
    expect(sendChat).toHaveBeenCalledWith('Calibrate residual risk formula');
    expect(await within(chat).findByText(/support team will reply here/i)).toBeInTheDocument();
    await userEvent.click(within(chat).getByRole('button', { name: 'Close chat' }));
    expect(screen.queryByRole('dialog', { name: 'AI TRUVIA Chat' })).not.toBeInTheDocument();
  });

  it('lists my tickets with the support reply and lets me answer', async () => {
    myTickets.mockResolvedValueOnce([ticket]);
    replyToTicket.mockResolvedValue({ ...ticket, status: 'OPEN' });
    renderAs(grc);
    await userEvent.click(await screen.findByRole('button', { name: /nessus sync timeout/i }));
    expect(screen.getByText('Restart the connector')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /scan.csv/ })).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText('Reply to ticket 7'), 'Thanks');
    await userEvent.click(screen.getByRole('button', { name: 'Send' }));
    expect(replyToTicket).toHaveBeenCalledWith(7, 'Thanks');
    expect(allTickets).not.toHaveBeenCalled();
  });

  it('gives administrators a support inbox with status control', async () => {
    allTickets.mockResolvedValue([ticket]);
    setTicketStatus.mockResolvedValue({ ...ticket, status: 'CLOSED' });
    renderAs(admin);
    const inbox = await screen.findByRole('region', { name: 'Support inbox' });
    expect(allTickets).toHaveBeenCalledWith('OPEN');
    await userEvent.click(await within(inbox).findByRole('button', { name: /nessus sync timeout/i }));
    await userEvent.selectOptions(within(inbox).getByLabelText('Status of ticket 7'), 'CLOSED');
    expect(setTicketStatus).toHaveBeenCalledWith(7, 'CLOSED');
  });
});
