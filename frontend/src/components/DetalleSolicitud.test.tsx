import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import type { Estado, Solicitud } from '@/lib/api';

import { DetalleSolicitud } from './DetalleSolicitud';

function solicitud(estado: Estado): Solicitud {
  return {
    id: '7d1c9e0a-0000-4000-8000-000000000001',
    numeroDocumento: '30111229',
    nombreCompleto: 'Ana Pérez',
    estado,
    fechaCreacion: '2026-11-29T23:00:00Z',
    fechaActualizacion: '2026-11-29T23:00:01Z',
    historial: [
      {
        fecha: '2026-11-29T23:00:00Z',
        estadoAnterior: null,
        estadoNuevo: 'PENDIENTE',
        motivo: 'Solicitud creada',
      },
    ],
  };
}

describe('DetalleSolicitud', () => {
  it('muestra aprobar y rechazar solo en REVISION_MANUAL', () => {
    render(<DetalleSolicitud solicitud={solicitud('REVISION_MANUAL')} onResolver={vi.fn()} />);

    expect(screen.getByRole('button', { name: 'Aprobar' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Rechazar' })).toBeInTheDocument();
  });

  it.each<Estado>(['APROBADA', 'RECHAZADA', 'PENDIENTE'])('no muestra acciones en %s', (estado) => {
    render(<DetalleSolicitud solicitud={solicitud(estado)} onResolver={vi.fn()} />);

    expect(screen.queryByRole('button', { name: 'Aprobar' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Rechazar' })).not.toBeInTheDocument();
  });

  it('muestra el historial', () => {
    render(<DetalleSolicitud solicitud={solicitud('APROBADA')} onResolver={vi.fn()} />);

    expect(screen.getByText('Solicitud creada')).toBeInTheDocument();
  });

  it('exige motivo antes de resolver', async () => {
    const onResolver = vi.fn().mockResolvedValue(undefined);
    render(<DetalleSolicitud solicitud={solicitud('REVISION_MANUAL')} onResolver={onResolver} />);

    fireEvent.click(screen.getByRole('button', { name: 'Aprobar' }));
    expect(await screen.findByText(/El motivo debe tener/)).toBeInTheDocument();
    expect(onResolver).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText('Motivo de la resolución'), {
      target: { value: '  Documentación verificada  ' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Rechazar' }));
    await waitFor(() =>
      expect(onResolver).toHaveBeenCalledWith('RECHAZADA', 'Documentación verificada'),
    );
  });
});
