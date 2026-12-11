import { coincideLugar } from './pedido-model';

describe('coincideLugar', () => {
  const CARPA = 'Carpa 12 — Pasillo 3';

  it('busca por el comienzo del número o del tipo', () => {
    expect(coincideLugar(CARPA, '12')).toBe(true);
    expect(coincideLugar(CARPA, 'carpa 1')).toBe(true);
    expect(coincideLugar(CARPA, '2')).toBe(false);
    expect(coincideLugar(CARPA, 'sombrilla 12')).toBe(false);
    expect(coincideLugar(CARPA, '')).toBe(true);
    expect(coincideLugar(null, '1')).toBe(false);
  });

  it('"pasillo N" busca ese pasillo y no una carpa con ese número', () => {
    expect(coincideLugar(CARPA, 'Pasillo 3')).toBe(true);
    expect(coincideLugar('Carpa 3 — Pasillo 7', 'pasillo 3')).toBe(false);
    expect(coincideLugar(CARPA, 'pasillo 3 12')).toBe(true);
    expect(coincideLugar('Sombrilla 3', 'pasillo 3')).toBe(false);
  });
});
