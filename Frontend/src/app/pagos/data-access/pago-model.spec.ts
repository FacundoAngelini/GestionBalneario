import { codigoOrigen, FILTROS_ESTADO, marcaDevolucion, rangoFechasInvalido } from './pago-model';

describe('pago-model', () => {
  it('el código de origen son los primeros 8 caracteres en mayúscula', () => {
    expect(codigoOrigen('abcdef12-3456-7890-abcd-ef1234567890')).toBe('ABCDEF12');
    expect(codigoOrigen(null)).toBe('—');
  });

  it('la marca de devolución acompaña al estado del pago', () => {
    expect(marcaDevolucion({ estadoDevolucion: 'NINGUNA' })).toBeNull();
    expect(marcaDevolucion({ estadoDevolucion: 'PENDIENTE' })?.texto).toBe('A devolver');
    expect(marcaDevolucion({ estadoDevolucion: 'DEVUELTO' })?.texto).toBe('Devuelto');
  });

  it('detecta fechas al revés (el backend responde 400)', () => {
    expect(rangoFechasInvalido({ fechaDesde: '2026-12-10', fechaHasta: '2026-12-01' })).toBe(true);
    expect(rangoFechasInvalido({ fechaDesde: '2026-12-01', fechaHasta: '2026-12-01' })).toBe(false);
    expect(rangoFechasInvalido({ fechaDesde: '2026-12-10', fechaHasta: '' })).toBe(false);
  });

  it('los filtros de estado son los del backend (EFiltroEstadoPago)', () => {
    expect(FILTROS_ESTADO.map((f) => f.valor)).toEqual(['APROBADO', 'PENDIENTE', 'A_DEVOLVER', 'DEVUELTO', 'ANULADO', 'RECHAZADO']);
  });
});
