import { errorDescuento, montoConDescuento } from './configuracion-model';

describe('configuracion-model', () => {
  it.each([0, 12.5, 50])('acepta %s %% como el backend', (valor) => {
    expect(errorDescuento(valor)).toBeNull();
  });

  it.each([-0.5, 50.5, 100])('rechaza %s %% como el backend', (valor) => {
    expect(errorDescuento(valor)).toBe('El descuento debe estar entre 0 y 50 %.');
  });

  it('vacío es obligatorio', () => {
    expect(errorDescuento(null)).toBe('El descuento es obligatorio.');
    expect(errorDescuento(Number.NaN)).toBe('El descuento es obligatorio.');
  });

  it('redondea a centavos igual que ReservaCobroServicio', () => {
    expect(montoConDescuento(10_000, 10)).toBe(9000);
    expect(montoConDescuento(999.99, 15)).toBe(849.99);
    expect(montoConDescuento(1000, 0)).toBe(1000);
  });
});
