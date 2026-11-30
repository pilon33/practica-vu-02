export const NOMBRE_MIN = 3;
export const NOMBRE_MAX = 120;
export const MOTIVO_MIN = 3;
export const MOTIVO_MAX = 500;

export function validarDocumento(valor: string): string | null {
  return /^[0-9]{7,8}$/.test(valor)
    ? null
    : 'El documento debe tener 7 u 8 dígitos, sin letras ni puntos';
}

export function validarNombre(valor: string): string | null {
  const largo = valor.trim().length;
  return largo >= NOMBRE_MIN && largo <= NOMBRE_MAX
    ? null
    : `El nombre debe tener entre ${NOMBRE_MIN} y ${NOMBRE_MAX} caracteres`;
}

export function validarMotivo(valor: string): string | null {
  const largo = valor.trim().length;
  return largo >= MOTIVO_MIN && largo <= MOTIVO_MAX
    ? null
    : `El motivo debe tener entre ${MOTIVO_MIN} y ${MOTIVO_MAX} caracteres`;
}
