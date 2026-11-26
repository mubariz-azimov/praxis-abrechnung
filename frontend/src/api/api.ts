import { HttpClient } from './httpClient';
import type { CatalogItem, Claim, ClaimStatus, Page } from './types';

export const http = new HttpClient(undefined, () => window.dispatchEvent(new Event('session-expired')));

const post = (body?: unknown, headers?: HeadersInit): RequestInit => ({
  method: 'POST',
  body: body === undefined ? undefined : JSON.stringify(body),
  headers,
});

export const claimsApi = {
  list: (page: number, status?: ClaimStatus) =>
    http.request<Page<Claim>>(`/api/claims?page=${page}&size=10${status ? `&status=${status}` : ''}`),
  get: (id: string) => http.request<Claim>(`/api/claims/${id}`),
  create: (quarter: string, patientPseudonym: string) =>
    http.request<Claim>('/api/claims', post({ quarter, patientPseudonym })),
  addItem: (id: string, serviceCode: string, quantity: number, treatmentDate: string) =>
    http.request<Claim>(`/api/claims/${id}/items`, post({ serviceCode, quantity, treatmentDate })),
  removeItem: (id: string, itemId: string) =>
    http.request<Claim>(`/api/claims/${id}/items/${itemId}`, { method: 'DELETE' }),
  submit: (id: string, idempotencyKey: string) =>
    http.request<Claim>(`/api/claims/${id}/submit`, post(undefined, { 'Idempotency-Key': idempotencyKey })),
  decide: (id: string, decision: 'APPROVED' | 'REJECTED', reason?: string) =>
    http.request<Claim>(`/api/claims/${id}/decision`, post({ decision, reason })),
};

export const catalogApi = {
  list: () => http.request<CatalogItem[]>('/api/catalog/items'),
  save: (item: Omit<CatalogItem, 'version'>) =>
    http.request<CatalogItem>(`/api/catalog/items/${item.code}`, {
      method: 'PUT',
      body: JSON.stringify({
        description: item.description,
        priceCents: item.priceCents,
        validFrom: item.validFrom,
        validTo: item.validTo || null,
        maxPerQuarter: item.maxPerQuarter,
      }),
    }),
};
