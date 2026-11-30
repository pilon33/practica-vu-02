import type { HistorialEstado } from '@/lib/api';
import { formatearFecha } from '@/lib/formato';

import { EstadoBadge } from './EstadoBadge';

export function HistorialTabla({ historial }: { historial: HistorialEstado[] }) {
  return (
    <table className="w-full text-left text-sm">
      <thead className="border-b border-slate-200 text-xs uppercase text-slate-500">
        <tr>
          <th className="py-2 pr-4">Fecha</th>
          <th className="py-2 pr-4">Estado anterior</th>
          <th className="py-2 pr-4">Estado nuevo</th>
          <th className="py-2">Motivo</th>
        </tr>
      </thead>
      <tbody className="divide-y divide-slate-100">
        {historial.map((h, i) => (
          <tr key={`${h.fecha}-${i}`}>
            <td className="py-2 pr-4 whitespace-nowrap text-slate-600">
              {formatearFecha(h.fecha)}
            </td>
            <td className="py-2 pr-4">
              {h.estadoAnterior ? <EstadoBadge estado={h.estadoAnterior} /> : '—'}
            </td>
            <td className="py-2 pr-4">
              <EstadoBadge estado={h.estadoNuevo} />
            </td>
            <td className="py-2 text-slate-700">{h.motivo}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
