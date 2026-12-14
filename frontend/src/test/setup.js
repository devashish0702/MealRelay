import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';
import { tokenStore } from '../api/tokenStore';

afterEach(() => {
  cleanup();
  tokenStore.clear();
  window.localStorage.clear();
  window.sessionStorage.clear();
});
