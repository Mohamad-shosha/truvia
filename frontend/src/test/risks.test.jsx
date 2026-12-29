import { describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from '../App';
import { AuthProvider } from '../context/AuthContext';
import { authService } from '../services/authService';
import { getExecutiveDashboard, getMyDashboard } from '../services/dashboardService';
import { createRisk, listRisks } from '../services/riskService';
import { myDashboard, sampleRisk } from './dashboardMocks';
import { scoreDomain } from '../components/charts/LineChart';
import { levelOf, percentChange } from '../utils/risk';

vi.mock('../services/authService', () => ({
  authService: { login: vi.fn(), getMe: vi.fn(), refresh: vi.fn(), logout: vi.fn(), changePassword: vi.fn() },
}));
vi.mock('../services/riskService', async () => (await import('./dashboardMocks')).riskServiceMock());
vi.mock('../services/riskRegisterApi.jsx', async () => {
  const { sampleRisk } = await import('./dashboardMocks');
  return {
    getRiskRegister: vi.fn(async ({ q } = {}) => {
      const content = q && !sampleRisk.title.toLowerCase().includes(q.toLowerCase()) ? [] : [sampleRisk];
      return { content, page: 0, size: 10, totalElements: content.length, totalPages: content.length ? 1 : 0, kpis: { totalTracked: 1, addedThisWeek: 0, criticalHighCount: 1, criticalHighPercentage: 100, inRemediationCount: 1, inRemediationPercentage: 100, closedMitigatedCount: 0, closedMitigatedPercentage: 0 } };
    }),
    getRiskDetail: vi.fn(async () => ({ risk: sampleRisk, aiRecommendations: ['Use parameterized queries.'], comments: [] })),
    getAiCorrelation: vi.fn(async () => ({ identifiedVectors: 1, headline: 'One attack path identified.', attackPaths: [{ riskId: 1, riskCode: 'RSK-001', riskTitle: sampleRisk.title, affectedAsset: 'Gateway', vectorSummary: 'Path summary', recommendedFix: 'Apply fix' }] })),
    resolveRisk: vi.fn(async () => ({ ...sampleRisk, status: 'CLOSED' })),
    assignRisk: vi.fn(async () => sampleRisk),
    addRiskComment: vi.fn(async () => ({ id: 1, riskId: 1, authorName: 'Gina', body: 'Comment', createdAt: '2026-11-22T08:00:00Z' })),
  };
});
vi.mock('../services/dashboardService', async () => (await import('./dashboardMocks')).dashboardServiceMock());

const grc = { id: 1, fullName: 'Gina Grc', email: 'gina@example.com', roles: ['ROLE_GRC_ANALYST'] };
const soc = { id: 4, fullName: 'Sam Soc', email: 'sam@example.com', roles: ['ROLE_SOC_ANALYST'] };
const pentester = { id: 5, fullName: 'Pia Pentest', email: 'pia@example.com', roles: ['ROLE_PENTESTER'] };

function renderAs(user, path = '/dashboard') {
  authService.refresh.mockResolvedValue({ accessToken: 't', user });
  authService.getMe.mockResolvedValue(user);
  getMyDashboard.mockResolvedValue(myDashboard(user));
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
}

describe('risk dashboard', () => {
  it('shows KPIs with deltas, trend, heat map, rings, top risks and activity', async () => {
    renderAs(grc);

    expect(await screen.findByRole('heading', { name: 'Security Dashboard' })).toBeInTheDocument();
    expect(await screen.findByText('Total risks')).toBeInTheDocument();
    const total = document.getElementById('kpi-total');
    expect(within(total).getByText('18')).toBeInTheDocument();
    expect(within(total).getByText(/up 13% vs previous period/i)).toBeInTheDocument();
    expect(within(document.getElementById('kpi-high')).getByText(/down 10% vs previous period/i)).toBeInTheDocument();
    expect(within(document.getElementById('kpi-high')).getByText('2 critical risks')).toBeInTheDocument();
    expect(screen.getByText('Compliance score')).toBeInTheDocument();
    expect(screen.getByText('Open incidents')).toBeInTheDocument();

    expect(screen.getByRole('img', { name: /organisational risk score per day/i })).toBeInTheDocument();
    expect(screen.getByRole('table', { name: /residual likelihood and impact/i })).toBeInTheDocument();
    expect(screen.getByRole('img', { name: /risks by status: in progress 8, open 10, closed 6/i })).toBeInTheDocument();
    expect(screen.getByRole('img', { name: /inherent level: critical 6, high 7/i })).toBeInTheDocument();

    const top = screen.getByRole('region', { name: /top risks/i });
    expect(within(top).getByText('AI-Driven Attacks & Deepfake Fraud')).toBeInTheDocument();
    expect(screen.getAllByText('RSK-001').length).toBeGreaterThan(0);

    const activity = screen.getByRole('region', { name: /recent activity/i });
    expect(await within(activity).findByText('RSK-006 updated')).toBeInTheDocument();
  });

  it('reloads for a different period and offers the report export', async () => {
    renderAs(grc);
    await screen.findByRole('heading', { name: 'Security Dashboard' });
    await screen.findByText('Total risks');
    expect(getExecutiveDashboard).toHaveBeenLastCalledWith(30);

    await userEvent.click(screen.getByRole('button', { name: /period: last 30 days/i }));
    await userEvent.click(screen.getByRole('menuitemradio', { name: /last 90 days/i }));
    expect(getExecutiveDashboard).toHaveBeenLastCalledWith(90);
    expect(screen.getByRole('button', { name: /export report/i })).toBeInTheDocument();
  });

  it('shows pentesters the read-only security dashboard', async () => {
    renderAs(pentester);
    expect(await screen.findByRole('heading', { name: 'Security Dashboard' })).toBeInTheDocument();
    expect(await screen.findByText('Total risks')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /risk register/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Generate' })).not.toBeInTheDocument();
  });
});

describe('risk register page', () => {
  it('lists risks and filters them by search', async () => {
    createRisk.mockResolvedValue({ ...sampleRisk, id: 2, code: 'RSK-002', sample: false });
    renderAs(grc, '/risks');

    expect(await screen.findByRole('heading', { name: /risk register/i })).toBeInTheDocument();
    expect(await screen.findByText('AI-Driven Attacks & Deepfake Fraud')).toBeInTheDocument();
    expect(screen.getByText('Showing 1 to 1 of 1 risks')).toBeInTheDocument();

    await userEvent.type(screen.getByRole('searchbox', { name: 'Filter risks' }), 'nothing-matches');
    expect(screen.getAllByText(/no risks match/i).length).toBeGreaterThan(0);
  });

  it('creates a risk and rejects residual above inherent client-side', async () => {
    createRisk.mockResolvedValue({ ...sampleRisk, id: 2, code: 'RSK-002', sample: false });
    renderAs(grc, '/risks');
    await userEvent.click(await screen.findByRole('button', { name: /add risk/i }));

    const dialog = screen.getByRole('dialog');
    await userEvent.type(within(dialog).getByLabelText('Risk Title'), 'Exposed admin panel');
    await userEvent.type(within(dialog).getByLabelText('Business Service'), 'Customer Portal');
    await userEvent.type(within(dialog).getByLabelText('Risk Owner'), 'SRE Manager');
    expect(within(dialog).getByLabelText('Domain / Category')).toHaveValue('');
    await userEvent.selectOptions(within(dialog).getByLabelText('Domain / Category'), 'Identity & IAM');
    await userEvent.selectOptions(within(dialog).getByLabelText('Response Strategy'), 'MITIGATE');
    await userEvent.selectOptions(within(dialog).getByLabelText('Risk Status'), 'OPEN');
    await userEvent.selectOptions(within(dialog).getAllByLabelText('Likelihood')[0], '3');
    await userEvent.selectOptions(within(dialog).getAllByLabelText('Impact')[0], '3');

    await userEvent.selectOptions(within(dialog).getAllByLabelText('Likelihood')[1], '5');
    await userEvent.selectOptions(within(dialog).getAllByLabelText('Impact')[1], '5');
    await userEvent.click(within(dialog).getByRole('button', { name: /^add risk$/i }));
    expect(within(dialog).getByText(/residual risk cannot be higher/i)).toBeInTheDocument();
    expect(createRisk).not.toHaveBeenCalled();

    await userEvent.selectOptions(within(dialog).getAllByLabelText('Likelihood')[0], '5');
    await userEvent.selectOptions(within(dialog).getAllByLabelText('Impact')[0], '5');
    expect(within(dialog).getAllByText(/critical/i).length).toBeGreaterThan(0);
    await userEvent.click(within(dialog).getByRole('button', { name: /^add risk$/i }));

    expect(createRisk).toHaveBeenCalledWith(
      expect.objectContaining({
        title: 'Exposed admin panel',
        businessService: 'Customer Portal',
        owner: 'SRE Manager',
        likelihood: 5,
        impact: 5,
        residualLikelihood: 5,
        residualImpact: 5,
        status: 'OPEN',
      }),
    );
    expect(await screen.findByText('RSK-002 created.')).toBeInTheDocument();
  });

  it('gives SOC analysts a read-only view', async () => {
    renderAs(soc, '/risks');
    await screen.findByText('AI-Driven Attacks & Deepfake Fraud');
    expect(screen.queryByRole('button', { name: /add risk/i })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: /view rsk-001/i }));
    expect(await screen.findByRole('heading', { name: /risk: ai-driven attacks/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^edit$/i })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: /back to risk register/i })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'AI Recommendations' })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Comments' })).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: /add comment/i }));
    expect(await screen.findByText(/no comments yet/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^delete$/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /mark as resolved/i })).not.toBeInTheDocument();
  });

  it('top-bar search opens the register filtered by the query', async () => {
    renderAs(grc);
    await screen.findByRole('heading', { name: 'Security Dashboard' });
    const search = screen.getByRole('searchbox', { name: 'Search risks' });
    await userEvent.type(search, 'ransomware{Enter}');
    expect(await screen.findByRole('heading', { name: /risk register/i })).toBeInTheDocument();
    expect(screen.getByRole('searchbox', { name: 'Filter risks' })).toHaveValue('ransomware');
  });
});

describe('risk helpers', () => {
  it('bands scores like the backend and computes percentage change', () => {
    expect([1, 4, 5, 9, 10, 15, 16, 25].map(levelOf)).toEqual([
      'LOW', 'LOW', 'MEDIUM', 'MEDIUM', 'HIGH', 'HIGH', 'CRITICAL', 'CRITICAL',
    ]);
    expect(percentChange(18, 16)).toBe(13);
    expect(percentChange(9, 10)).toBe(-10);
    expect(percentChange(5, null)).toBeNull();
    expect(percentChange(5, 0)).toBeNull();
  });

  it('pads the trend axis to readable bounds', () => {
    expect(scoreDomain([61, 68])).toEqual([50, 80]);
    expect(scoreDomain([])).toEqual([0, 100]);
    expect(scoreDomain([2, 3])).toEqual([0, 20]);
  });
});
