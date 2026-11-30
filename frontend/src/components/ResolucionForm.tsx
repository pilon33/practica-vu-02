'use client';

import { useState } from 'react';

import type { Decision } from '@/lib/api';
import { MOTIVO_MAX, validarMotivo } from '@/lib/validacion';

type Props = {
  onResolver: (decision: Decision, motivo: string) => Promise<void>;
};

export function ResolucionForm({ onResolver }: Props) {
  const [motivo, setMotivo] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [enviando, setEnviando] = useState<Decision | null>(null);

  async function resolver(decision: Decision) {
    const invalido = validarMotivo(motivo);
    if (invalido) {
      setError(invalido);
      return;
    }
    setError(null);
    setEnviando(decision);
    try {
      await onResolver(decision, motivo.trim());
    } finally {
      setEnviando(null);
    }
  }

  return (
    <div className="space-y-3">
      <label className="block text-sm font-medium text-slate-700" htmlFor="motivo">
        Motivo de la resolución
      </label>
      <textarea
        id="motivo"
        value={motivo}
        maxLength={MOTIVO_MAX}
        onChange={(e) => setMotivo(e.target.value)}
        rows={3}
        className="w-full rounded-md border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none"
        placeholder="Ej.: Documentación verificada por operador"
        aria-invalid={error !== null}
        aria-describedby={error ? 'motivo-error' : undefined}
      />
      {error && (
        <p id="motivo-error" className="text-sm text-rose-600">
          {error}
        </p>
      )}
      <div className="flex gap-3">
        <button
          type="button"
          onClick={() => resolver('APROBADA')}
          disabled={enviando !== null}
          className="rounded-md bg-emerald-600 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-700 disabled:opacity-50"
        >
          {enviando === 'APROBADA' ? 'Aprobando…' : 'Aprobar'}
        </button>
        <button
          type="button"
          onClick={() => resolver('RECHAZADA')}
          disabled={enviando !== null}
          className="rounded-md bg-rose-600 px-4 py-2 text-sm font-medium text-white hover:bg-rose-700 disabled:opacity-50"
        >
          {enviando === 'RECHAZADA' ? 'Rechazando…' : 'Rechazar'}
        </button>
      </div>
    </div>
  );
}
