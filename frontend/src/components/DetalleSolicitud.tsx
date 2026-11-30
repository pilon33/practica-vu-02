import type { Decision, Solicitud } from '@/lib/api';
import { formatearFecha } from '@/lib/formato';

import { EstadoBadge } from './EstadoBadge';
import { HistorialTabla } from './HistorialTabla';
import { ResolucionForm } from './ResolucionForm';

type Props = {
  solicitud: Solicitud;
  onResolver: (decision: Decision, motivo: string) => Promise<void>;
};

export function DetalleSolicitud({ solicitud, onResolver }: Props) {
  return (
    <div className="space-y-6">
      <section className="rounded-lg border border-slate-200 bg-white p-6">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h1 className="text-xl font-semibold text-slate-900">{solicitud.nombreCompleto}</h1>
            <p className="text-sm text-slate-600">Documento {solicitud.numeroDocumento}</p>
          </div>
          <EstadoBadge estado={solicitud.estado} />
        </div>
        <dl className="mt-4 grid grid-cols-2 gap-4 text-sm">
          <div>
            <dt className="text-slate-500">Creada</dt>
            <dd>{formatearFecha(solicitud.fechaCreacion)}</dd>
          </div>
          <div>
            <dt className="text-slate-500">Última actualización</dt>
            <dd>{formatearFecha(solicitud.fechaActualizacion)}</dd>
          </div>
          <div className="col-span-2">
            <dt className="text-slate-500">Id</dt>
            <dd className="font-mono text-xs">{solicitud.id}</dd>
          </div>
        </dl>
      </section>

      {solicitud.estado === 'REVISION_MANUAL' && (
        <section className="rounded-lg border border-amber-200 bg-amber-50/50 p-6">
          <h2 className="mb-3 text-base font-semibold text-slate-900">Resolución manual</h2>
          <ResolucionForm onResolver={onResolver} />
        </section>
      )}

      <section className="rounded-lg border border-slate-200 bg-white p-6">
        <h2 className="mb-3 text-base font-semibold text-slate-900">Historial</h2>
        <HistorialTabla historial={solicitud.historial} />
      </section>
    </div>
  );
}
