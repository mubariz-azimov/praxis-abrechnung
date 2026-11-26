import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { catalogApi } from '../api/api';
import type { CatalogItem } from '../api/types';
import { ErrorMessage } from '../components/ErrorMessage';
import { formatCents, formatDate } from '../format';

type Draft = Omit<CatalogItem, 'version'>;

const empty: Draft = { code: '', description: '', priceCents: 0, validFrom: '', validTo: null, maxPerQuarter: 1 };

export function AdminPage() {
  const [items, setItems] = useState<CatalogItem[] | null>(null);
  const [draft, setDraft] = useState<Draft>(empty);
  const [error, setError] = useState<unknown>(null);
  const [saved, setSaved] = useState<string | null>(null);

  const reload = useCallback(() => catalogApi.list().then(setItems).catch(setError), []);
  useEffect(() => {
    reload();
  }, [reload]);

  async function save(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setSaved(null);
    try {
      const item = await catalogApi.save(draft);
      setSaved(`${item.code} gespeichert (Version ${item.version}).`);
      reload();
    } catch (e) {
      setError(e);
    }
  }

  const set = <K extends keyof Draft>(key: K, value: Draft[K]) => setDraft({ ...draft, [key]: value });

  return (
    <div className="split">
      <section>
        <h2>Leistungskatalog</h2>
        {items === null ? <p className="muted">Lade …</p> : (
          <table className="selectable">
            <thead>
              <tr><th>Code</th><th>Beschreibung</th><th className="num">Preis</th><th>Gültig</th><th className="num">Max/Q</th></tr>
            </thead>
            <tbody>
              {items.map((item) => (
                <tr key={item.code} onClick={() => setDraft(item)} className={draft.code === item.code ? 'active' : undefined}>
                  <td className="mono">{item.code}</td>
                  <td>{item.description}</td>
                  <td className="num">{formatCents(item.priceCents)}</td>
                  <td>{formatDate(item.validFrom)} bis {item.validTo ? formatDate(item.validTo) : 'offen'}</td>
                  <td className="num">{item.maxPerQuarter}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
      <section>
        <form className="panel stacked-form" onSubmit={save}>
          <h2>{items?.some((i) => i.code === draft.code) ? `Position ${draft.code} ändern` : 'Neue Position'}</h2>
          <label>Code<input value={draft.code} onChange={(e) => set('code', e.target.value)} pattern="\d{5}" required /></label>
          <label>Beschreibung<input value={draft.description} onChange={(e) => set('description', e.target.value)} required /></label>
          <label>Preis in Cent<input type="number" min={0} value={draft.priceCents} onChange={(e) => set('priceCents', Number(e.target.value))} /></label>
          <label>Gültig ab<input type="date" value={draft.validFrom} onChange={(e) => set('validFrom', e.target.value)} required /></label>
          <label>Gültig bis (optional)<input type="date" value={draft.validTo ?? ''} onChange={(e) => set('validTo', e.target.value || null)} /></label>
          <label>Höchstmenge pro Quartal<input type="number" min={1} value={draft.maxPerQuarter} onChange={(e) => set('maxPerQuarter', Number(e.target.value))} /></label>
          <div className="actions">
            <button type="button" onClick={() => setDraft(empty)}>Neu</button>
            <button className="primary">Speichern</button>
          </div>
          {saved && <p className="success" role="status">{saved}</p>}
          <ErrorMessage error={error} />
        </form>
      </section>
    </div>
  );
}
