import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { MapaBalneario } from '../../data-access/mapa-model';
import { GestionMapa } from './gestion-mapa';

const MAPA: MapaBalneario = {
  url: 'https://res.cloudinary.com/demo/mapa.jpg',
  descripcion: 'Plano de pasillos',
  fechaSubida: '2026-12-09T10:00:00',
};

describe('GestionMapa', () => {
  let fixture: ComponentFixture<GestionMapa>;
  let http: HttpTestingController;
  let confirmar: ReturnType<typeof vi.fn>;

  const raiz = () => fixture.nativeElement as HTMLElement;
  const obtener = () => http.expectOne((r) => r.method === 'GET' && r.url.endsWith('/mapa'));
  const boton = (texto: string) =>
    Array.from(raiz().querySelectorAll('button')).find((b) => b.textContent?.includes(texto)) as
      | HTMLButtonElement
      | undefined;

  beforeEach(async () => {
    confirmar = vi.fn().mockResolvedValue(true);
    await TestBed.configureTestingModule({
      imports: [GestionMapa],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: Dialogos, useValue: { confirmar, avisar: vi.fn().mockResolvedValue(undefined) } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(GestionMapa);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('sin mapa ofrece agregarlo y no muestra Quitar', () => {
    obtener().flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(raiz().querySelector('app-subir-imagen')).not.toBeNull();
    expect(raiz().textContent).toContain('Sin imagen');
    expect(boton('Quitar mapa')).toBeUndefined();
  });

  it('con mapa muestra la imagen actual y deja quitarlo', () => {
    obtener().flush(MAPA);
    fixture.detectChanges();

    const img = raiz().querySelector('app-subir-imagen img') as HTMLImageElement;
    expect(img.getAttribute('src')).toBe(MAPA.url);
    expect(img.getAttribute('alt')).toBe('Plano de pasillos');
    expect(raiz().textContent).toContain('Plano de pasillos');
    expect(boton('Quitar mapa')).toBeDefined();
  });

  it('quitar pide confirmación y llama al backend', async () => {
    obtener().flush(MAPA);
    fixture.detectChanges();

    boton('Quitar mapa')!.click();
    await fixture.whenStable();

    expect(confirmar).toHaveBeenCalled();
    http.expectOne((r) => r.method === 'DELETE' && r.url.endsWith('/mapa')).flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(boton('Quitar mapa')).toBeUndefined();
  });

  it('si no confirma, no quita nada', async () => {
    confirmar.mockResolvedValue(false);
    obtener().flush(MAPA);
    fixture.detectChanges();

    boton('Quitar mapa')!.click();
    await fixture.whenStable();

    http.expectNone((r) => r.method === 'DELETE');
  });

  it('una descripción de más de 150 caracteres muestra el error', () => {
    obtener().flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    const campo = raiz().querySelector('#descripcion-mapa') as HTMLInputElement;
    campo.value = 'a'.repeat(151);
    campo.dispatchEvent(new Event('input'));
    campo.dispatchEvent(new Event('blur'));
    fixture.detectChanges();

    expect(raiz().querySelector('mat-error')?.textContent).toContain('La descripción no puede superar los 150 caracteres.');
  });

  it('si falla la carga muestra el error y deja reintentar', () => {
    obtener().flush({ message: 'caído' }, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(raiz().querySelector('[role="alert"]')).not.toBeNull();
    boton('Reintentar')!.click();
    obtener().flush(MAPA);
  });
});
