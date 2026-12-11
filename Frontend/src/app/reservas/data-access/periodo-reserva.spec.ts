import { limitePagoEnBalneario, plazoDeCancelacionVigente } from './periodo-reserva';

describe('plazoDeCancelacionVigente', () => {
  // Empieza el 14/12 a las 00:00 de Argentina: el límite es el 12/12 a las 00:00
  const LIMITE = Date.parse('2026-12-12T00:00:00-03:00');

  it.each([
    ['con días de sobra', LIMITE - 5 * 86_400_000, true],
    ['1 ms antes del límite', LIMITE - 1, true],
    ['justo en el límite', LIMITE, true],
    ['1 ms después del límite', LIMITE + 1, false],
    ['con la reserva empezada', LIMITE + 3 * 86_400_000, false],
  ])('%s', (_caso, ahora, esperado) => {
    expect(plazoDeCancelacionVigente('2026-12-14', ahora)).toBe(esperado);
  });

  it('con una fecha inválida no se puede cancelar', () => {
    expect(plazoDeCancelacionVigente('', LIMITE)).toBe(false);
  });
});

describe('limitePagoEnBalneario', () => {
  it('es hoy más 2 días, también al cambiar de año', () => {
    expect(limitePagoEnBalneario(Date.parse('2026-12-30T12:00:00-03:00'))).toBe('2027-01-01');
  });

  it('cambia a la medianoche argentina, no a la de otra zona', () => {
    expect(limitePagoEnBalneario(Date.parse('2026-12-11T23:59:59-03:00'))).toBe('2026-12-13');
    expect(limitePagoEnBalneario(Date.parse('2026-12-12T00:00:00-03:00'))).toBe('2026-12-14');
  });
});
