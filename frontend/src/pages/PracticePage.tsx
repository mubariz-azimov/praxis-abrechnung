import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { catalogApi, claimsApi } from '../api/api';
import type { CatalogItem, Claim, Page } from '../api/types';
import { ErrorMessage } from '../components/ErrorMessage';
import { ItemsTable } from '../components/ItemsTable';
import { StatusBadge } from '../components/StatusBadge';
import { currentQuarter, formatCents, formatDateTime, statusLabel } from '../format';

export function PracticePage() {
  const [claims, setClaims] = useState<Page<Claim> | null>(null);
  const [selected, setSelected] = useState<Claim | null>(null);
  const [catalog, setCatalog] = useState<CatalogItem[]>([]);
  const [error, setError] = useState<unknown>(null);

  const reload = useCallback(async () => {
    try {
      setClaims(await claimsApi.list(0));
    } catch (e) {
      setError(e);
    }
  }, []);

  useEffect(() => {
    reload();
    catalogApi.list().then(setCatalog).catch(setError);
  }, [reload]);

  function updated(claim: Claim) {
    setSelected(claim);
    reload();
  }

  return (
    <div className="split">
      <section>
        <NewClaimForm onCreated={updated} />
        <h2>Meine Abrechnungen</h2>
        <ErrorMessage error={error} />
        {claims === null ? <p className="muted">Lade …</p> : claims.content.length === 0 ? (
          <p className="muted">Noch keine Abrechnungen. Legen Sie oben die erste an.</p>
        ) : (
          <table className="selectable">
            <thead>
              <tr><th>Quartal</th><th>Patient (Pseudonym)</th><th>Status</th><th className="num">Betrag</th></tr>
            </thead>
            <tbody>
              {claims.content.map((claim) => (
                <tr key={claim.id} onClick={() => setSelected(claim)}
                    className={selected?.id === claim.id ? 'active' : undefined}>
                  <td>{claim.quarter}</td>
                  <td className="mono">{claim.patientPseudonym}</td>
                  <td><StatusBadge status={claim.status} /></td>
                  <td className="num">{formatCents(claim.totalAmountCents)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
      <section>
        {selected
          ? <ClaimEditor key={selected.id} claim={selected} catalog={catalog} onChange={updated} />
          : <p className="muted placeholder">Abrechnung links auswählen, um Positionen zu bearbeiten.</p>}
      </section>
    </div>
  );
}

function NewClaimForm({ onCreated }: { onCreated: (claim: Claim) => void }) {
  const [quarter, setQuarter] = useState(currentQuarter());
  const [pseudonym, setPseudonym] = useState('');
  const [error, setError] = useState<unknown>(null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    try {
      onCreated(await claimsApi.create(quarter, pseudonym));
      setPseudonym('');
    } catch (e) {
      setError(e);
    }
  }

  return (
    <form className="panel inline-form" onSubmit={submit}>
      <h2>Neue Abrechnung</h2>
      <label>
        Quartal
        <input value={quarter} onChange={(e) => setQuarter(e.target.value)} pattern="\d{4}-Q[1-4]" required />
      </label>
      <label>
        Patienten-Pseudonym
        <input value={pseudonym} onChange={(e) => setPseudonym(e.target.value)} placeholder="z. B. PSN-4711-AB"
               pattern="[A-Za-z0-9\-]{8,64}" title="8 bis 64 Zeichen, nur Buchstaben, Ziffern und Bindestrich" required />
      </label>
      <button className="primary">Anlegen</button>
      <ErrorMessage error={error} />
      <p className="hint">Keine Namen eingeben. Gespeichert wird nur das Pseudonym (DSGVO).</p>
    </form>
  );
}

interface EditorProps {
  claim: Claim;
  catalog: CatalogItem[];
  onChange: (claim: Claim) => void;
}

function ClaimEditor({ claim, catalog, onChange }: EditorProps) {
  const [code, setCode] = useState(catalog[0]?.code ?? '');
  const [quantity, setQuantity] = useState(1);
  const [date, setDate] = useState('');
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  // One key per claim: a retried submit (timeout, double click) is recognised by the server.
  const idempotencyKey = useRef(crypto.randomUUID());
  const isDraft = claim.status === 'DRAFT';

  async function run(action: () => Promise<Claim>) {
    setBusy(true);
    setError(null);
    try {
      onChange(await action());
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  }

  function addItem(event: FormEvent) {
    event.preventDefault();
    run(() => claimsApi.addItem(claim.id, code, quantity, date));
  }

  return (
    <div className="panel">
      <header className="editor-header">
        <div>
          <h2>Abrechnung {claim.quarter}</h2>
          <p className="muted mono">{claim.patientPseudonym}</p>
        </div>
        <StatusBadge status={claim.status} />
      </header>

      <ItemsTable items={claim.items} onRemove={isDraft ? (id) => run(() => claimsApi.removeItem(claim.id, id)) : undefined} />
      <p className="total">Gesamtbetrag <strong>{formatCents(claim.totalAmountCents)}</strong></p>

      {isDraft && (
        <>
          <form className="inline-form" onSubmit={addItem}>
            <label>
              Leistung
              <select value={code} onChange={(e) => setCode(e.target.value)} required>
                {catalog.map((item) => (
                  <option key={item.code} value={item.code}>{item.code} {item.description}</option>
                ))}
              </select>
            </label>
            <label>
              Menge
              <input type="number" min={1} max={99} value={quantity} onChange={(e) => setQuantity(Number(e.target.value))} />
            </label>
            <label>
              Behandlungsdatum
              <input type="date" value={date} onChange={(e) => setDate(e.target.value)} required />
            </label>
            <button disabled={busy}>Hinzufügen</button>
          </form>
          <button className="primary" disabled={busy || claim.items.length === 0}
                  onClick={() => run(() => claimsApi.submit(claim.id, idempotencyKey.current))}>
            {busy ? 'Prüfe …' : 'Einreichen'}
          </button>
        </>
      )}
      <ErrorMessage error={error} />

      <h3>Verlauf</h3>
      <ol className="history">
        {claim.history.map((change, i) => (
          <li key={i}>
            <span>{formatDateTime(change.changedAt)}</span>
            <span>{statusLabel[change.to]}</span>
            <span className="muted">{change.changedBy}{change.reason ? `: ${change.reason}` : ''}</span>
          </li>
        ))}
      </ol>
    </div>
  );
}
