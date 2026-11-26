import { ApiError } from '../api/httpClient';

/** Turns an API error into a short German message; plausibility violations are listed. */
export function ErrorMessage({ error }: { error: unknown }) {
  if (!error) return null;
  if (!(error instanceof ApiError)) {
    return <p className="alert" role="alert">Unerwarteter Fehler. Bitte erneut versuchen.</p>;
  }
  const { problem } = error;
  if (problem.violations?.length) {
    return (
      <div className="alert" role="alert">
        <p>Die Plausibilitätsprüfung hat Fehler gefunden:</p>
        <ul>
          {problem.violations.map((v, i) => <li key={i}>{v.message}</li>)}
        </ul>
      </div>
    );
  }
  return <p className="alert" role="alert">{messageFor(error)}</p>;
}

function messageFor(error: ApiError): string {
  switch (error.status) {
    case 409:
      return 'Diese Abrechnung wurde inzwischen von jemand anderem geändert oder entschieden. Die Ansicht wurde aktualisiert.';
    case 429:
      return 'Zu viele Anfragen. Bitte kurz warten.';
    case 503:
      return `Der Leistungskatalog ist gerade nicht erreichbar. Bitte in ${error.retryAfterSeconds ?? 30} Sekunden erneut versuchen.`;
    case 403:
      return 'Für diese Aktion fehlt die Berechtigung.';
    default:
      return error.problem.detail ?? error.problem.title ?? `Fehler ${error.status}`;
  }
}
