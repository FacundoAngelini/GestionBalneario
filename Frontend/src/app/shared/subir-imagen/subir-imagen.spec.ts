import { HttpErrorResponse } from '@angular/common/http';
import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
import { MENSAJES_IMAGEN } from '../../core/constants/imagenes.constants';
import { Dialogos } from '../mensaje-dialog/dialogos';
import { SubirImagen } from './subir-imagen';

const PNG = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0];

@Component({
  imports: [SubirImagen],
  template: `<app-subir-imagen [subir]="subir()" [imagenActual]="actual()" (subida)="subidas.push($event)" />`,
})
class Anfitrion {
  readonly subir = signal<(archivo: File) => Observable<string>>(() => of('ok'));
  readonly actual = signal<string | null>(null);
  readonly subidas: string[] = [];
}

describe('SubirImagen', () => {
  let fixture: ComponentFixture<Anfitrion>;
  let anfitrion: Anfitrion;
  let componente: SubirImagen<string>;
  let avisar: ReturnType<typeof vi.fn>;

  const raiz = () => fixture.nativeElement as HTMLElement;

  // Simula elegir un archivo en el input
  const elegir = async (archivo: File) => {
    const entrada = { files: [archivo], value: 'C:\\fakepath\\' + archivo.name };
    await (componente as unknown as { alElegir(e: unknown): Promise<void> }).alElegir({ target: entrada });
    fixture.detectChanges();
  };

  const boton = (texto: string) =>
    Array.from(raiz().querySelectorAll('button')).find((b) => b.textContent?.includes(texto)) as HTMLButtonElement;

  beforeEach(async () => {
    // jsdom no implementa las URL de objetos
    URL.createObjectURL = vi.fn(() => 'blob:vista-previa');
    URL.revokeObjectURL = vi.fn();
    avisar = vi.fn().mockResolvedValue(undefined);

    await TestBed.configureTestingModule({
      imports: [Anfitrion],
      providers: [{ provide: Dialogos, useValue: { avisar } }],
    }).compileComponents();

    fixture = TestBed.createComponent(Anfitrion);
    anfitrion = fixture.componentInstance;
    fixture.detectChanges();
    componente = fixture.debugElement.children[0].componentInstance;
  });

  it('sin imagen muestra el botón para elegir', () => {
    expect(raiz().textContent).toContain('Sin imagen');
    expect(boton('Elegir imagen')).toBeTruthy();
    expect(raiz().querySelector('input[type=file]')?.getAttribute('accept')).toBe('image/jpeg,image/png,image/webp');
  });

  it('muestra la imagen actual', () => {
    anfitrion.actual.set('https://res.cloudinary.com/demo/foto.jpg');
    fixture.detectChanges();
    expect(raiz().querySelector('img')?.getAttribute('src')).toBe('https://res.cloudinary.com/demo/foto.jpg');
    expect(boton('Elegir otra imagen')).toBeTruthy();
  });

  it('un archivo que no es imagen muestra el error y no deja subir', async () => {
    await elegir(new File([new TextEncoder().encode('texto')], 'falso.jpg', { type: 'image/jpeg' }));

    expect(raiz().querySelector('[role=alert]')?.textContent).toContain(MENSAJES_IMAGEN.formato);
    expect(raiz().querySelector('img')).toBeNull();
    expect(boton('Subir imagen')).toBeUndefined();
  });

  it('una imagen válida muestra la vista previa, se sube y avisa al padre', async () => {
    const subir = vi.fn(() => of('ok'));
    anfitrion.subir.set(subir);
    fixture.detectChanges();

    await elegir(new File([new Uint8Array(PNG)], 'playa.png', { type: 'image/png' }));
    expect(raiz().querySelector('img')?.getAttribute('src')).toBe('blob:vista-previa');
    expect(raiz().textContent).toContain('playa.png');

    boton('Subir imagen').click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(subir).toHaveBeenCalledWith(expect.objectContaining({ name: 'playa.png' }));
    expect(anfitrion.subidas).toEqual(['ok']);
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:vista-previa');
    expect(raiz().querySelector('img')).toBeNull();
  });

  it('cancelar descarta la imagen elegida', async () => {
    await elegir(new File([new Uint8Array(PNG)], 'playa.png', { type: 'image/png' }));
    boton('Cancelar').click();
    fixture.detectChanges();

    expect(raiz().querySelector('img')).toBeNull();
    expect(boton('Elegir imagen')).toBeTruthy();
  });

  it('el error del backend se muestra en el diálogo y conserva la imagen elegida', async () => {
    anfitrion.subir.set(() =>
      throwError(() => new HttpErrorResponse({ status: 413, error: { message: 'La imagen supera los 5 MB' } })),
    );
    fixture.detectChanges();

    await elegir(new File([new Uint8Array(PNG)], 'playa.png', { type: 'image/png' }));
    boton('Subir imagen').click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(avisar).toHaveBeenCalledWith('error', 'No se pudo subir la imagen', 'La imagen supera los 5 MB');
    expect(anfitrion.subidas).toEqual([]);
    expect(boton('Subir imagen')).toBeTruthy();
  });
});
