import type { components } from './api-types';

type Schemas = components['schemas'];

export type Estado = Schemas['EstadoSolicitud'];
export type Decision = Schemas['DecisionManual'];
export type HistorialEstado = Omit<Schemas['HistorialEstado'], 'estadoAnterior'> & {
  estadoAnterior?: Estado | null;
};
export type Solicitud = Omit<Schemas['Solicitud'], 'historial'> & { historial: HistorialEstado[] };
export type SolicitudResumen = Schemas['SolicitudResumen'];
export type PaginaSolicitudes = Schemas['PaginaSolicitudes'];
export type SolicitudCreate = Schemas['SolicitudCreate'];
export type ResolucionManual = Schemas['ResolucionManual'];
export type ErrorCampo = Schemas['ErrorCampo'];

export const ESTADOS: Estado[] = ['PENDIENTE', 'APROBADA', 'RECHAZADA', 'REVISION_MANUAL'];

export const API_URL = process.env.NEXT_PUBLIC_API_URL ?? 'http://localhost:8080';

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
    readonly codigo?: string,
    readonly errores: ErrorCampo[] = [],
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

/** Convierte una respuesta de error (RFC 7807 con `codigo`) en un ApiError. */
export function aApiError(status: number, cuerpo: unknown): ApiError {
  if (cuerpo && typeof cuerpo === 'object') {
    const problema = cuerpo as Partial<Schemas['Problema']>;
    const mensaje = problema.detail ?? problema.title ?? `Error HTTP ${status}`;
    return new ApiError(status, mensaje, problema.codigo, problema.errores ?? []);
  }
  return new ApiError(status, `Error HTTP ${status}`);
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let respuesta: Response;
  try {
    respuesta = await fetch(`${API_URL}${path}`, {
      ...init,
      headers: { Accept: 'application/json', ...init?.headers },
      cache: 'no-store',
    });
  } catch {
    throw new ApiError(0, 'No se pudo conectar con el servidor');
  }
  if (!respuesta.ok) {
    const cuerpo: unknown = await respuesta.json().catch(() => null);
    throw aApiError(respuesta.status, cuerpo);
  }
  return (await respuesta.json()) as T;
}

function postJson<T>(path: string, body: unknown): Promise<T> {
  return request<T>(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
}

export const api = {
  listar({ estado, page = 0, size = 20 }: { estado?: Estado; page?: number; size?: number }) {
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    if (estado) params.set('estado', estado);
    return request<PaginaSolicitudes>(`/api/solicitudes?${params}`);
  },
  obtener(id: string) {
    return request<Solicitud>(`/api/solicitudes/${encodeURIComponent(id)}`);
  },
  crear(body: SolicitudCreate) {
    return postJson<Solicitud>('/api/solicitudes', body);
  },
  resolver(id: string, body: ResolucionManual) {
    return postJson<Solicitud>(`/api/solicitudes/${encodeURIComponent(id)}/resolucion`, body);
  },
};

export function esEstado(valor: string | null): valor is Estado {
  return valor !== null && (ESTADOS as string[]).includes(valor);
}
