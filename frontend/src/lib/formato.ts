const FORMATO = new Intl.DateTimeFormat('es-AR', {
  dateStyle: 'short',
  timeStyle: 'medium',
  timeZone: 'America/Argentina/Buenos_Aires',
});

export function formatearFecha(iso: string): string {
  return FORMATO.format(new Date(iso));
}
