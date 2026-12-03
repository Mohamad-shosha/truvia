import '@testing-library/jest-dom/vitest';
import { afterEach, vi } from 'vitest';
import { cleanup } from '@testing-library/react';

// Every workspace page loads the user's preferences, photo and notifications: answer those locally in all tests.
vi.mock('../services/accountService', (importOriginal) => import('./accountMocks').then((m) => m.accountServiceModule(importOriginal)));

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

if (!window.matchMedia) {
  window.matchMedia = () => ({
    matches: false,
    addEventListener() {},
    removeEventListener() {},
    addListener() {},
    removeListener() {},
  });
}
