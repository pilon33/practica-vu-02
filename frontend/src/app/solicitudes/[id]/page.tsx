import { Suspense } from 'react';

import { PantallaDetalle } from '@/components/PantallaDetalle';

export default function DetalleSolicitudPage() {
  return (
    <Suspense fallback={<p className="text-slate-500">Cargando…</p>}>
      <PantallaDetalle />
    </Suspense>
  );
}
