'use client';

import { useRouter } from 'next/navigation';
import { type FormEvent, useState } from 'react';

import { api, ApiError } from '@/lib/api';
import { validarDocumento, validarNombre } from '@/lib/validacion';

type Errores = { numeroDocumento?: string; nombreCompleto?: string };

export function AltaSolicitudForm() {
  const router = useRouter();
  const [numeroDocumento, setNumeroDocumento] = useState('');
  const [nombreCompleto, setNombreCompleto] = useState('');
  const [errores, setErrores] = useState<Errores>({});
  const [errorGeneral, setErrorGeneral] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  async function enviar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const nuevos: Errores = {
      numeroDocumento: validarDocumento(numeroDocumento) ?? undefined,
      nombreCompleto: validarNombre(nombreCompleto) ?? undefined,
    };
    setErrores(nuevos);
    setErrorGeneral(null);
    if (nuevos.numeroDocumento || nuevos.nombreCompleto) return;

    setEnviando(true);
    try {
      const creada = await api.crear({ numeroDocumento, nombreCompleto: nombreCompleto.trim() });
      router.push(`/solicitudes/${creada.id}`);
    } catch (error) {
      if (error instanceof ApiError) {
        setErrorGeneral(error.message);
        const porCampo: Errores = {};
        for (const { campo, mensaje } of error.errores) {
          if (campo === 'numeroDocumento' || campo === 'nombreCompleto') porCampo[campo] = mensaje;
        }
        setErrores(porCampo);
      } else {
        setErrorGeneral('Error inesperado');
      }
      setEnviando(false);
    }
  }

  return (
    <form
      onSubmit={enviar}
      noValidate
      className="space-y-4 rounded-lg border border-slate-200 bg-white p-6"
    >
      <div>
        <label htmlFor="numeroDocumento" className="block text-sm font-medium text-slate-700">
          Número de documento
        </label>
        <input
          id="numeroDocumento"
          inputMode="numeric"
          autoComplete="off"
          value={numeroDocumento}
          onChange={(e) => setNumeroDocumento(e.target.value)}
          aria-invalid={Boolean(errores.numeroDocumento)}
          aria-describedby={errores.numeroDocumento ? 'numeroDocumento-error' : undefined}
          className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm"
          placeholder="30111222"
        />
        {errores.numeroDocumento && (
          <p id="numeroDocumento-error" className="mt-1 text-sm text-rose-600">
            {errores.numeroDocumento}
          </p>
        )}
      </div>
      <div>
        <label htmlFor="nombreCompleto" className="block text-sm font-medium text-slate-700">
          Nombre completo
        </label>
        <input
          id="nombreCompleto"
          autoComplete="off"
          value={nombreCompleto}
          onChange={(e) => setNombreCompleto(e.target.value)}
          aria-invalid={Boolean(errores.nombreCompleto)}
          aria-describedby={errores.nombreCompleto ? 'nombreCompleto-error' : undefined}
          className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm"
          placeholder="Ana Pérez"
        />
        {errores.nombreCompleto && (
          <p id="nombreCompleto-error" className="mt-1 text-sm text-rose-600">
            {errores.nombreCompleto}
          </p>
        )}
      </div>
      {errorGeneral && (
        <p role="alert" className="rounded-md bg-rose-50 p-3 text-sm text-rose-700">
          {errorGeneral}
        </p>
      )}
      <button
        type="submit"
        disabled={enviando}
        className="rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-60"
      >
        {enviando ? 'Verificando…' : 'Crear solicitud'}
      </button>
    </form>
  );
}
