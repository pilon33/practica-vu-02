'use client';

import Link from 'next/link';
import { useParams } from 'next/navigation';
import { useCallback, useEffect, useState } from 'react';

import { DetalleSolicitud } from '@/components/DetalleSolicitud';
import { api, ApiError, type Decision, type Solicitud } from '@/lib/api';

type Estado =
  | { tipo: 'cargando' }
  | { tipo: 'ok'; solicitud: Solicitud }
  | { tipo: 'no-encontrada' }
  | { tipo: 'error'; mensaje: string };

function aEstado(error: unknown): Estado {
  if (error instanceof ApiError && error.status === 404) return { tipo: 'no-encontrada' };
  return { tipo: 'error', mensaje: error instanceof ApiError ? error.message : 'Error inesperado' };
}

export function PantallaDetalle() {
  const { id } = useParams<{ id: string }>();
  const [estado, setEstado] = useState<Estado>({ tipo: 'cargando' });
  const [aviso, setAviso] = useState<string | null>(null);

  const cargar = useCallback(
    () =>
      api.obtener(id).then(
        (solicitud) => setEstado({ tipo: 'ok', solicitud }),
        (e: unknown) => setEstado(aEstado(e)),
      ),
    [id],
  );

  useEffect(() => {
    let vigente = true;
    api.obtener(id).then(
      (solicitud) => vigente && setEstado({ tipo: 'ok', solicitud }),
      (e: unknown) => vigente && setEstado(aEstado(e)),
    );
    return () => {
      vigente = false;
    };
  }, [id]);

  async function resolver(decision: Decision, motivo: string) {
    setAviso(null);
    try {
      const solicitud = await api.resolver(id, { decision, motivo });
      setEstado({ tipo: 'ok', solicitud });
    } catch (e) {
      setAviso(e instanceof ApiError ? e.message : 'Error inesperado');
      if (e instanceof ApiError && e.status === 409) await cargar();
    }
  }

  return (
    <div className="space-y-4">
      <Link href="/solicitudes" className="text-sm text-slate-600 hover:underline">
        ← Volver al listado
      </Link>
      {aviso && (
        <p role="alert" className="rounded-md bg-rose-50 p-3 text-sm text-rose-700">
          {aviso}
        </p>
      )}
      {estado.tipo === 'cargando' && <p className="text-slate-500">Cargando…</p>}
      {estado.tipo === 'no-encontrada' && (
        <p className="rounded-md bg-slate-100 p-4 text-slate-700">Solicitud no encontrada</p>
      )}
      {estado.tipo === 'error' && (
        <p className="rounded-md bg-rose-50 p-4 text-rose-700">{estado.mensaje}</p>
      )}
      {estado.tipo === 'ok' && (
        <DetalleSolicitud solicitud={estado.solicitud} onResolver={resolver} />
      )}
    </div>
  );
}
