import { describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from '../App';
import { AuthProvider } from '../context/AuthContext';
import { authService } from '../services/authService';

vi.mock('../services/authService', () => ({
  authService: {
    login: vi.fn(),
    getMe: vi.fn(),
    refresh: vi.fn(),
    logout: vi.fn(),
    changePassword: vi.fn(),
  },
}));

function renderApp(path = '/') {
  authService.refresh.mockRejectedValue({ status: 401, message: 'no session' });
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
}

describe('Request a Demo page', () => {
  it('opens from the landing-page CTA and is directly routable', async () => {
    const { unmount } = renderApp();
    await userEvent.click(screen.getAllByRole('link', { name: 'Book a demo' })[0]);
    expect(await screen.findByRole('heading', { name: 'Request a Demo' })).toBeInTheDocument();

    unmount();
    renderApp('/request-demo');
    expect(await screen.findByRole('heading', { name: 'See your risk. Plan your next move.' })).toBeInTheDocument();
  });

  it('shows the next theme as a labeled button and toggles between Figma themes', async () => {
    document.documentElement.dataset.theme = 'light';
    renderApp('/request-demo');

    await userEvent.click(await screen.findByRole('button', { name: 'Dark mode' }));
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
    expect(screen.getByRole('button', { name: 'Light mode' })).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Light mode' }));
    expect(document.documentElement).toHaveAttribute('data-theme', 'light');
  });

  it('retains the legacy form fields, required status, and company-size options', async () => {
    renderApp('/request-demo');
    const form = await screen.findByRole('heading', { name: 'Request a Demo' }).then((heading) => heading.closest('form'));

    expect(within(form).getByLabelText('Full Name *')).toBeRequired();
    expect(within(form).getByLabelText(/Work Email/)).toHaveAttribute('type', 'email');
    expect(within(form).getByLabelText(/Work Email/)).toBeRequired();
    expect(within(form).getByLabelText('Company Name *')).toBeRequired();
    expect(within(form).getByLabelText('Job Title *')).toBeRequired();
    expect(within(form).getByLabelText('Company Size *')).toBeRequired();
    expect(within(form).getByLabelText('Message (optional)')).not.toBeRequired();
    expect(within(form).getAllByRole('option').map((option) => option.textContent)).toEqual([
      'Select number of employees',
      '1–50 employees',
      '51–200 employees',
      '201–500 employees',
      '501–1,000 employees',
      '1,001–5,000 employees',
      '5,001+ employees',
    ]);
  });

  it('shows the Figma work-email error and clears it when corrected', async () => {
    renderApp('/request-demo');
    const email = await screen.findByLabelText(/Work Email/);

    await userEvent.type(email, 'alex@');
    await userEvent.tab();
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Enter a valid work email address.',
    );
    expect(email).toHaveAttribute('aria-invalid', 'true');

    await userEvent.clear(email);
    await userEvent.type(email, 'alex@company.com');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(email).not.toHaveAttribute('aria-invalid');
  });

  it('keeps form submission local and clearly identifies the frontend-only limitation', async () => {
    renderApp('/request-demo');
    await userEvent.type(await screen.findByLabelText('Full Name *'), 'Alex Morgan');
    await userEvent.type(screen.getByLabelText(/Work Email/), 'alex@company.com');
    await userEvent.type(screen.getByLabelText('Company Name *'), 'Acme Inc.');
    await userEvent.type(screen.getByLabelText('Job Title *'), 'Head of Security');
    await userEvent.selectOptions(screen.getByLabelText('Company Size *'), '51–200 employees');
    await userEvent.type(screen.getByLabelText('Message (optional)'), 'I would like to explore risk workflows.');
    await userEvent.click(screen.getByRole('button', { name: 'Request a Demo' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'This frontend-only preview cannot send demo requests.',
    );
    expect(screen.queryByText('REQUEST RECEIVED')).not.toBeInTheDocument();
    expect(screen.getByLabelText('Full Name *')).toHaveValue('Alex Morgan');
    expect(authService.login).not.toHaveBeenCalled();
  });
});
