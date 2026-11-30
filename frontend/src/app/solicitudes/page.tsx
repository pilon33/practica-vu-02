import { Suspense } from 'react';

import { ListadoSolicitudes } from '@/components/ListadoSolicitudes';

export default function SolicitudesPage() {
  return (
    <div className="space-y-4">
      <h1 className="text-xl font-semibold text-slate-900">Solicitudes de onboarding</h1>
      <Suspense fallback={<p className="text-slate-500">Cargando…</p>}>
        <ListadoSolicitudes />
      </Suspense>
    </div>
  );
}
