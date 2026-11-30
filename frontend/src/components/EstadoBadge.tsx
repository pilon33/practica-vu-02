import type { Estado } from '@/lib/api';

const ESTILOS: Record<Estado, string> = {
  PENDIENTE: 'bg-slate-100 text-slate-700 ring-slate-300',
  APROBADA: 'bg-emerald-50 text-emerald-700 ring-emerald-300',
  RECHAZADA: 'bg-rose-50 text-rose-700 ring-rose-300',
  REVISION_MANUAL: 'bg-amber-50 text-amber-800 ring-amber-300',
};

export const ETIQUETAS: Record<Estado, string> = {
  PENDIENTE: 'Pendiente',
  APROBADA: 'Aprobada',
  RECHAZADA: 'Rechazada',
  REVISION_MANUAL: 'Revisión manual',
};

export function EstadoBadge({ estado }: { estado: Estado }) {
  return (
    <span
      data-estado={estado}
      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset ${ESTILOS[estado]}`}
    >
      {ETIQUETAS[estado]}
    </span>
  );
}
