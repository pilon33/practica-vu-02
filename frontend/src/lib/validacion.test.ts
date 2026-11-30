import { describe, expect, it } from 'vitest';

import { validarDocumento, validarMotivo, validarNombre } from './validacion';

describe('validarDocumento', () => {
  it.each(['1234567', '30111222'])('acepta %s', (doc) => {
    expect(validarDocumento(doc)).toBeNull();
  });

  it.each(['123456', '123456789', '30a11222', '30.111.222', ''])('rechaza %s', (doc) => {
    expect(validarDocumento(doc)).not.toBeNull();
  });
});

describe('validarNombre', () => {
  it('recorta espacios antes de medir', () => {
    expect(validarNombre('  Ana  ')).toBeNull();
    expect(validarNombre('  a  ')).not.toBeNull();
  });

  it('rechaza más de 120 caracteres', () => {
    expect(validarNombre('a'.repeat(121))).not.toBeNull();
  });
});

describe('validarMotivo', () => {
  it('exige al menos 3 caracteres', () => {
    expect(validarMotivo('ok')).not.toBeNull();
    expect(validarMotivo('Documentación verificada')).toBeNull();
  });
});
