'use client';

import Link from 'next/link';
import { usePathname, useRouter, useSearchParams } from 'next/navigation';
import { useEffect, useState } from 'react';

import { api, ApiError, esEstado, ESTADOS, type PaginaSolicitudes } from '@/lib/api';
import { formatearFecha } from '@/lib/formato';

import { EstadoBadge, ETIQUETAS } from './EstadoBadge';

const TAMANIO = 10;

type Resultado = { clave: string; pagina?: PaginaSolicitudes; error?: string };

export function ListadoSolicitudes() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  const estadoParam = searchParams.get('estado');
  const estado = esEstado(estadoParam) ? estadoParam : undefined;
  const page = Math.max(0, Number.parseInt(searchParams.get('page') ?? '0', 10) || 0);
  const clave = `${estado ?? ''}|${page}`;

  const [resultado, setResultado] = useState<Resultado | null>(null);

  useEffect(() => {
    let vigente = true;
    api
      .listar({ estado, page, size: TAMANIO })
      .then((pagina) => vigente && setResultado({ clave, pagina }))
      .catch(
        (e: unknown) =>
          vigente &&
          setResultado({
            clave,
            error: e instanceof ApiError ? e.message : 'Error inesperado',
          }),
      );
    return () => {
      vigente = false;
    };
  }, [clave, estado, page]);

  function navegar(nuevoEstado: string | undefined, nuevaPagina: number) {
    const params = new URLSearchParams();
    if (nuevoEstado) params.set('estado', nuevoEstado);
    if (nuevaPagina > 0) params.set('page', String(nuevaPagina));
    const query = params.toString();
    router.push(query ? `${pathname}?${query}` : pathname);
  }

  const cargando = resultado?.clave !== clave;
  const pagina = cargando ? undefined : resultado?.pagina;
  const error = cargando ? undefined : resultado?.error;

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <label className="flex items-center gap-2 text-sm text-slate-700">
          Estado
          <select
            aria-label="Filtrar por estado"
            value={estado ?? ''}
            onChange={(e) => navegar(e.target.value || undefined, 0)}
            className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
          >
            <option value="">Todos</option>
            {ESTADOS.map((e) => (
              <option key={e} value={e}>
                {ETIQUETAS[e]}
              </option>
            ))}
          </select>
        </label>
        <Link
          href="/solicitudes/nueva"
          className="rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Nueva solicitud
        </Link>
      </div>

      {error && <p className="rounded-md bg-rose-50 p-3 text-sm text-rose-700">{error}</p>}

      <div className="overflow-hidden rounded-lg border border-slate-200 bg-white">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-2">Documento</th>
              <th className="px-4 py-2">Nombre</th>
              <th className="px-4 py-2">Estado</th>
              <th className="px-4 py-2">Creada</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {cargando && (
              <tr>
                <td colSpan={4} className="px-4 py-6 text-center text-slate-500">
                  Cargando…
                </td>
              </tr>
            )}
            {pagina && pagina.content.length === 0 && (
              <tr>
                <td colSpan={4} className="px-4 py-6 text-center text-slate-500">
                  No hay solicitudes
                </td>
              </tr>
            )}
            {pagina?.content.map((s) => (
              <tr
                key={s.id}
                onClick={() => router.push(`/solicitudes/${s.id}`)}
                className="cursor-pointer hover:bg-slate-50"
              >
                <td className="px-4 py-2 font-mono">
                  <Link href={`/solicitudes/${s.id}`} onClick={(e) => e.stopPropagation()}>
                    {s.numeroDocumento}
                  </Link>
                </td>
                <td className="px-4 py-2">{s.nombreCompleto}</td>
                <td className="px-4 py-2">
                  <EstadoBadge estado={s.estado} />
                </td>
                <td className="px-4 py-2 text-slate-600">{formatearFecha(s.fechaCreacion)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {pagina && pagina.totalPages > 0 && (
        <div className="flex items-center justify-between text-sm text-slate-600">
          <span>
            Página {pagina.page + 1} de {pagina.totalPages} · {pagina.totalElements} solicitudes
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => navegar(estado, page - 1)}
              disabled={page === 0}
              className="rounded-md border border-slate-300 px-3 py-1.5 disabled:opacity-40"
            >
              Anterior
            </button>
            <button
              type="button"
              onClick={() => navegar(estado, page + 1)}
              disabled={page + 1 >= pagina.totalPages}
              className="rounded-md border border-slate-300 px-3 py-1.5 disabled:opacity-40"
            >
              Siguiente
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
