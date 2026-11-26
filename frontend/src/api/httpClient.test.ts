import { describe, expect, it, vi } from 'vitest';
import { HttpClient } from './httpClient';

const tokens = (accessToken: string) => ({
  accessToken, tokenType: 'Bearer', expiresIn: 300, username: 'praxis1', role: 'PRACTICE',
});

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

/** Fake backend: /api/claims accepts only "fresh" tokens, refresh hands out "fresh". */
function fakeBackend(refreshOk = true) {
  let refreshCalls = 0;
  const fetchFn = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    if (url === '/api/auth/refresh') {
      refreshCalls++;
      await new Promise((resolve) => setTimeout(resolve, 10));
      return refreshOk ? json(200, tokens('fresh')) : json(401, { status: 401, title: 'Unauthorized' });
    }
    if (url === '/api/auth/login') return json(200, tokens('expired'));
    const auth = new Headers(init?.headers).get('Authorization');
    return auth === 'Bearer fresh' ? json(200, { ok: true }) : json(401, { status: 401, title: 'Unauthorized' });
  });
  return { fetchFn, refreshCalls: () => refreshCalls };
}

describe('HttpClient token refresh', () => {
  it('refreshes once on 401 and repeats the request with the new token', async () => {
    const backend = fakeBackend();
    const client = new HttpClient(backend.fetchFn);
    await client.login('praxis1', 'secret');

    await expect(client.request('/api/claims')).resolves.toEqual({ ok: true });
    expect(backend.refreshCalls()).toBe(1);
  });

  it('shares one refresh between parallel requests (no reuse detection)', async () => {
    const backend = fakeBackend();
    const client = new HttpClient(backend.fetchFn);
    await client.login('praxis1', 'secret');

    await Promise.all([client.request('/api/claims'), client.request('/api/claims'), client.request('/api/claims')]);

    expect(backend.refreshCalls()).toBe(1);
  });

  it('reports an expired session when the refresh fails', async () => {
    const backend = fakeBackend(false);
    const onSessionExpired = vi.fn();
    const client = new HttpClient(backend.fetchFn, onSessionExpired);
    await client.login('praxis1', 'secret');

    await expect(client.request('/api/claims')).rejects.toMatchObject({ status: 401 });
    expect(onSessionExpired).toHaveBeenCalledOnce();
  });

  it('does not try to refresh when the login itself fails', async () => {
    const fetchFn = vi.fn(async () => json(401, { status: 401, detail: 'Invalid username or password' }));
    const client = new HttpClient(fetchFn);

    await expect(client.login('praxis1', 'wrong')).rejects.toMatchObject({ status: 401 });
    expect(fetchFn).toHaveBeenCalledOnce();
  });
});
