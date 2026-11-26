import type { ClaimItem } from '../api/types';
import { formatCents, formatDate } from '../format';

interface Props {
  items: ClaimItem[];
  onRemove?: (itemId: string) => void;
}

export function ItemsTable({ items, onRemove }: Props) {
  if (items.length === 0) {
    return <p className="muted">Noch keine Leistungspositionen.</p>;
  }
  return (
    <table>
      <thead>
        <tr>
          <th>Code</th>
          <th className="num">Menge</th>
          <th>Behandlung</th>
          <th className="num">Preis</th>
          {onRemove && <th aria-label="Aktionen" />}
        </tr>
      </thead>
      <tbody>
        {items.map((item) => (
          <tr key={item.id}>
            <td className="mono">{item.serviceCode}</td>
            <td className="num">{item.quantity}</td>
            <td>{formatDate(item.treatmentDate)}</td>
            <td className="num">{formatCents(item.frozenPriceCents)}</td>
            {onRemove && (
              <td className="num">
                <button className="link" onClick={() => onRemove(item.id)}>Entfernen</button>
              </td>
            )}
          </tr>
        ))}
      </tbody>
    </table>
  );
}
