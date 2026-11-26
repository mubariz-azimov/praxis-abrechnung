import type { Problem, TokenResponse } from './types';

export class ApiError extends Error {
  constructor(readonly problem: Problem, readonly retryAfterSeconds: number | null = null) {
    super(problem.detail ?? problem.title ?? `HTTP ${problem.status}`);
  }

  get status(): number {
    return this.problem.status;
  }
}

type FetchFn = typeof fetch;

/**
 * Small fetch wrapper with automatic token refresh.
 * - The access token lives only in memory (never localStorage).
 * - The refresh token is an HttpOnly cookie the browser sends to /api/auth/refresh.
 * - On 401 the client refreshes once and repeats the request.
 * - Parallel 401s share ONE refresh call: two refreshes with the same cookie would trigger
 *   the server's reuse detection and revoke the session (ADR-0006).
 */
export class HttpClient {
  private accessToken: string | null = null;
  private refreshInFlight: Promise<TokenResponse | null> | null = null;

  constructor(
    private readonly fetchFn: FetchFn = (input, init) => fetch(input, init),
    private readonly onSessionExpired: () => void = () => {},
  ) {}

  async login(username: string, password: string): Promise<TokenResponse> {
    const tokens = await this.send<TokenResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    });
    this.accessToken = tokens.accessToken;
    return tokens;
  }

  /** Uses the refresh cookie; also restores the session after a page reload. */
  refresh(): Promise<TokenResponse | null> {
    if (!this.refreshInFlight) {
      this.refreshInFlight = this.doRefresh().finally(() => {
        this.refreshInFlight = null;
      });
    }
    return this.refreshInFlight;
  }

  async logout(): Promise<void> {
    this.accessToken = null;
    await this.fetchFn('/api/auth/logout', { method: 'POST', credentials: 'same-origin' });
  }

  async request<T>(path: string, init: RequestInit = {}): Promise<T> {
    try {
      return await this.send<T>(path, init);
    } catch (error) {
      if (!(error instanceof ApiError) || error.status !== 401 || path.startsWith('/api/auth/')) {
        throw error;
      }
      const tokens = await this.refresh();
      if (!tokens) {
        this.onSessionExpired();
        throw error;
      }
      return this.send<T>(path, init);
    }
  }

  private async doRefresh(): Promise<TokenResponse | null> {
    const response = await this.fetchFn('/api/auth/refresh', { method: 'POST', credentials: 'same-origin' });
    if (!response.ok) {
      this.accessToken = null;
      return null;
    }
    const tokens = (await response.json()) as TokenResponse;
    this.accessToken = tokens.accessToken;
    return tokens;
  }

  private async send<T>(path: string, init: RequestInit): Promise<T> {
    const headers = new Headers(init.headers);
    if (init.body) headers.set('Content-Type', 'application/json');
    if (this.accessToken) headers.set('Authorization', `Bearer ${this.accessToken}`);

    const response = await this.fetchFn(path, { ...init, headers, credentials: 'same-origin' });
    if (!response.ok) {
      throw new ApiError(await readProblem(response), retryAfter(response));
    }
    if (response.status === 204) return undefined as T;
    return (await response.json()) as T;
  }
}

async function readProblem(response: Response): Promise<Problem> {
  try {
    const body = (await response.json()) as Partial<Problem>;
    return { ...body, status: response.status };
  } catch {
    return { status: response.status, title: response.statusText };
  }
}

function retryAfter(response: Response): number | null {
  const value = response.headers.get('Retry-After');
  return value ? Number(value) : null;
}
