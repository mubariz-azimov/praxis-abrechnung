import { useCallback, useEffect, useState } from 'react';
import { claimsApi } from '../api/api';
import { ApiError } from '../api/httpClient';
import type { Claim, Page } from '../api/types';
import { ErrorMessage } from '../components/ErrorMessage';
import { ItemsTable } from '../components/ItemsTable';
import { formatCents, formatDateTime } from '../format';

export function ReviewerPage() {
  const [page, setPage] = useState(0);
  const [claims, setClaims] = useState<Page<Claim> | null>(null);
  const [error, setError] = useState<unknown>(null);

  const reload = useCallback(async () => {
    try {
      setClaims(await claimsApi.list(page, 'SUBMITTED'));
    } catch (e) {
      setError(e);
    }
  }, [page]);

  useEffect(() => {
    reload();
  }, [reload]);

  return (
    <section>
      <h2>Eingereichte Abrechnungen</h2>
      <ErrorMessage error={error} />
      {claims === null ? <p className="muted">Lade …</p> : claims.content.length === 0 ? (
        <p className="muted">Keine offenen Abrechnungen. Neue Einreichungen erscheinen hier.</p>
      ) : (
        <>
          <div className="review-list">
            {claims.content.map((claim) => <ReviewCard key={claim.id} claim={claim} onDecided={reload} />)}
          </div>
          <nav className="pager" aria-label="Seiten">
            <button disabled={page === 0} onClick={() => setPage(page - 1)}>Zurück</button>
            <span>Seite {claims.page + 1} von {Math.max(claims.totalPages, 1)}</span>
            <button disabled={page + 1 >= claims.totalPages} onClick={() => setPage(page + 1)}>Weiter</button>
          </nav>
        </>
      )}
    </section>
  );
}

function ReviewCard({ claim, onDecided }: { claim: Claim; onDecided: () => void }) {
  const [rejecting, setRejecting] = useState(false);
  const [reason, setReason] = useState('');
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  async function decide(decision: 'APPROVED' | 'REJECTED') {
    setBusy(true);
    setError(null);
    try {
      await claimsApi.decide(claim.id, decision, decision === 'REJECTED' ? reason : undefined);
      onDecided();
    } catch (e) {
      setError(e);
      // 409: someone else decided first; reload so the card disappears after the message was shown.
      if (e instanceof ApiError && e.status === 409) setTimeout(onDecided, 2500);
    } finally {
      setBusy(false);
    }
  }

  return (
    <article className="panel">
      <header className="editor-header">
        <div>
          <h3>{claim.practiceId}, {claim.quarter}</h3>
          <p className="muted">
            <span className="mono">{claim.patientPseudonym}</span>, eingereicht {formatDateTime(claim.history.at(-1)!.changedAt)}
          </p>
        </div>
        <strong>{formatCents(claim.totalAmountCents)}</strong>
      </header>
      <ItemsTable items={claim.items} />
      {rejecting ? (
        <div className="reject-form">
          <label>
            Begründung der Ablehnung
            <textarea value={reason} onChange={(e) => setReason(e.target.value)} maxLength={500} rows={2} />
          </label>
          <div className="actions">
            <button onClick={() => setRejecting(false)}>Abbrechen</button>
            <button className="danger" disabled={busy || reason.trim() === ''} onClick={() => decide('REJECTED')}>
              Ablehnen
            </button>
          </div>
        </div>
      ) : (
        <div className="actions">
          <button onClick={() => setRejecting(true)}>Ablehnen …</button>
          <button className="primary" disabled={busy} onClick={() => decide('APPROVED')}>Freigeben</button>
        </div>
      )}
      <ErrorMessage error={error} />
    </article>
  );
}
