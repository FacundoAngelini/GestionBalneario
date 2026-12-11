import { TestBed } from '@angular/core/testing';
import { Dialogos } from './dialogos';

describe('Dialogos', () => {
  let dialogos: Dialogos;

  const botones = () => Array.from(document.querySelectorAll<HTMLButtonElement>('mat-dialog-actions button'));
  const textos = () => botones().map((b) => b.textContent!.trim());
  const esperarModal = () => vi.waitFor(() => expect(textos().join('')).not.toBe(''));
  const esperarCierre = () => vi.waitFor(() => expect(botones()).toEqual([]));

  beforeEach(() => {
    dialogos = TestBed.inject(Dialogos);
  });

  it('confirmar ofrece Cancelar y Confirmar, con el principal al final', async () => {
    const respuesta = dialogos.confirmar('Título', 'Mensaje');
    await esperarModal();
    expect(textos()).toEqual(['Cancelar', 'Confirmar']);

    botones()[1].click();
    expect(await respuesta).toBe(true);
    await esperarCierre();
  });

  it('se puede cambiar el texto del botón de salida, que devuelve false', async () => {
    const respuesta = dialogos.confirmar('Cancelar la reserva', 'Mensaje', 'Sí, cancelar', 'Volver');
    await esperarModal();
    expect(textos()).toEqual(['Volver', 'Sí, cancelar']);

    botones()[0].click();
    expect(await respuesta).toBe(false);
    await esperarCierre();
  });

  it('avisar muestra un solo botón', async () => {
    const respuesta = dialogos.avisar('info', 'Título', 'Mensaje');
    await esperarModal();
    expect(textos()).toEqual(['Aceptar']);

    botones()[0].click();
    await respuesta;
    await esperarCierre();
  });
});
