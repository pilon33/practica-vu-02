import Link from 'next/link';

import { AltaSolicitudForm } from '@/components/AltaSolicitudForm';

export default function NuevaSolicitudPage() {
  return (
    <div className="mx-auto max-w-lg space-y-4">
      <Link href="/solicitudes" className="text-sm text-slate-600 hover:underline">
        ← Volver al listado
      </Link>
      <h1 className="text-xl font-semibold text-slate-900">Nueva solicitud de onboarding</h1>
      <p className="text-sm text-slate-600">
        La identidad se verifica contra el padrón al crear la solicitud.
      </p>
      <AltaSolicitudForm />
    </div>
  );
}
