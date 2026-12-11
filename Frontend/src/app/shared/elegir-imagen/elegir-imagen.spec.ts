import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MENSAJES_IMAGEN } from '../../core/constants/imagenes.constants';
import { ElegirImagen } from './elegir-imagen';

const PNG = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0];

@Component({
  imports: [ElegirImagen],
  template: `<app-elegir-imagen etiqueta="Frente del DNI" (elegida)="elegidas.push($event)" />`,
})
class Anfitrion {
  readonly elegidas: (File | null)[] = [];
}

describe('ElegirImagen', () => {
  let fixture: ComponentFixture<Anfitrion>;
  let anfitrion: Anfitrion;
  let componente: ElegirImagen;

  const raiz = () => fixture.nativeElement as HTMLElement;
  const elegir = async (archivo: File) => {
    const entrada = { files: [archivo], value: 'C:\\fakepath\\' + archivo.name };
    await (componente as unknown as { alElegir(e: unknown): Promise<void> }).alElegir({ target: entrada });
    fixture.detectChanges();
  };
  const boton = (texto: string) =>
    Array.from(raiz().querySelectorAll('button')).find((b) => b.textContent?.includes(texto)) as HTMLButtonElement;

  beforeEach(async () => {
    URL.createObjectURL = vi.fn(() => 'blob:vista-previa');
    URL.revokeObjectURL = vi.fn();
    await TestBed.configureTestingModule({ imports: [Anfitrion] }).compileComponents();
    fixture = TestBed.createComponent(Anfitrion);
    anfitrion = fixture.componentInstance;
    fixture.detectChanges();
    componente = fixture.debugElement.children[0].componentInstance;
  });

  it('una imagen válida se muestra y se emite, sin subirla', async () => {
    const archivo = new File([new Uint8Array(PNG)], 'frente.png', { type: 'image/png' });
    await elegir(archivo);
    expect(anfitrion.elegidas).toEqual([archivo]);
    expect(raiz().querySelector('img')?.getAttribute('src')).toBe('blob:vista-previa');
    expect(raiz().textContent).toContain('frente.png');
  });

  it('un archivo que no es imagen muestra el error y emite null', async () => {
    await elegir(new File(['%PDF-1.7 hola'], 'frente.jpg', { type: 'image/jpeg' }));
    expect(anfitrion.elegidas).toEqual([null]);
    expect(raiz().textContent).toContain(MENSAJES_IMAGEN.formato);
  });

  it('quitar libera la vista previa y emite null', async () => {
    await elegir(new File([new Uint8Array(PNG)], 'frente.png', { type: 'image/png' }));
    boton('Quitar').click();
    fixture.detectChanges();
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:vista-previa');
    expect(anfitrion.elegidas.at(-1)).toBeNull();
    expect(boton('Elegir foto')).toBeTruthy();
  });
});
