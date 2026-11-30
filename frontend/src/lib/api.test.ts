import { afterEach, describe, expect, it, vi } from 'vitest';

import { aApiError, api, ApiError } from './api';

describe('aApiError', () => {
  it('toma detail, codigo y errores del ProblemDetail', () => {
    const error = aApiError(422, {
      title: 'Límite diario excedido',
      status: 422,
      detail: 'El documento ya tiene 3 solicitudes hoy',
      codigo: 'LIMITE_DIARIO_EXCEDIDO',
    });

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(422);
    expect(error.codigo).toBe('LIMITE_DIARIO_EXCEDIDO');
    expect(error.message).toBe('El documento ya tiene 3 solicitudes hoy');
  });

  it('incluye los errores por campo', () => {
    const error = aApiError(400, {
      title: 'Datos inválidos',
      status: 400,
      codigo: 'VALIDACION',
      errores: [{ campo: 'numeroDocumento', mensaje: 'inválido' }],
    });

    expect(error.errores).toEqual([{ campo: 'numeroDocumento', mensaje: 'inválido' }]);
  });

  it('usa un mensaje genérico si el cuerpo no es un problema', () => {
    expect(aApiError(500, null).message).toBe('Error HTTP 500');
  });
});

describe('api', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('arma la URL del listado con filtro y paginación', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValue(new Response(JSON.stringify({ content: [] }), { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    await api.listar({ estado: 'REVISION_MANUAL', page: 2, size: 10 });

    expect(fetchMock.mock.calls[0][0]).toBe(
      'http://localhost:8080/api/solicitudes?page=2&size=10&estado=REVISION_MANUAL',
    );
  });

  it('lanza ApiError con el codigo del backend', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(JSON.stringify({ status: 409, title: 'x', codigo: 'TRANSICION_INVALIDA' }), {
          status: 409,
        }),
      ),
    );

    await expect(
      api.resolver('1', { decision: 'APROBADA', motivo: 'ok ok' }),
    ).rejects.toMatchObject({
      status: 409,
      codigo: 'TRANSICION_INVALIDA',
    });
  });

  it('informa cuando no hay conexión', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));

    await expect(api.obtener('1')).rejects.toMatchObject({
      status: 0,
      message: 'No se pudo conectar con el servidor',
    });
  });
});
