import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { MapaBalneario } from '../../../mapa/data-access/mapa-model';
import { MapaDialog } from '../../../mapa/ui/mapa-dialog/mapa-dialog';
import { SeleccionReserva } from '../../../reservas/data-access/seleccion-reserva';
import { RecursoCatalogo } from '../../data-access/recurso-model';
import { Catalogo } from './catalogo';

const PRECIOS = [{ modalidad: 'DIA' as const, precio: 1000, fechaVigencia: '2000-01-01', fechaCaducada: '2100-12-31' }];

const recurso = (r: Partial<RecursoCatalogo> & Pick<RecursoCatalogo, 'publicId' | 'nombre' | 'tipo'>): RecursoCatalogo => ({
  sectorPublicId: 's1',
  sectorNombre: 'Sector Norte',
  numero: 1,
  pasillo: null,
  capacidad: null,
  tamanio: null,
  precios: PRECIOS,
  ...r,
});

const CARPA = recurso({ publicId: 'c1', nombre: 'Carpa 4', tipo: 'CARPA', pasillo: 2, capacidad: 6 });
const SOMBRILLA = recurso({ publicId: 's1', nombre: 'Sombrilla 7', tipo: 'SOMBRILLA', tamanio: 'GRANDE' });

describe('Catalogo: mapa y pasillo', () => {
  let fixture: ComponentFixture<Catalogo>;
  let http: HttpTestingController;
  let abrir: ReturnType<typeof vi.fn>;

  const raiz = () => fixture.nativeElement as HTMLElement;
  const botonMapa = () =>
    Array.from(raiz().querySelectorAll('button')).find((b) => b.textContent?.includes('Ver mapa del balneario'));
  const tarjeta = (nombre: string) =>
    Array.from(raiz().querySelectorAll('.recurso')).find((t) => t.textContent?.includes(nombre)) as HTMLElement;

  const iniciar = (mapa: MapaBalneario | null) => {
    http.expectOne((r) => r.url.endsWith('/temporada')).flush(null, { status: 404, statusText: 'Not Found' });
    const req = http.expectOne((r) => r.url.endsWith('/mapa'));
    if (mapa) req.flush(mapa);
    else req.flush(null, { status: 204, statusText: 'No Content' });
    http.expectOne((r) => r.url.endsWith('/recursos/catalogo')).flush([CARPA, SOMBRILLA]);
    fixture.detectChanges();
  };

  beforeEach(async () => {
    abrir = vi.fn();
    await TestBed.configureTestingModule({
      imports: [Catalogo],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: AuthClient,
          useValue: {
            usuarioLogueado: signal(false),
            esCliente: () => false,
            esPersonal: () => false,
            etiquetaRol: signal(''),
          },
        },
        { provide: MatDialog, useValue: { open: abrir } },
      ],
    }).compileComponents();

    // jsdom no implementa matchMedia; el catálogo lo usa para saber si es un celular
    vi.stubGlobal('matchMedia', vi.fn().mockReturnValue({
        matches: false,
        addListener: vi.fn(),
        removeListener: vi.fn(),
        addEventListener: vi.fn(),
        removeEventListener: vi.fn(),
      }));

    // Búsqueda ya hecha: el catálogo la repite al abrirse
    const seleccion = TestBed.inject(SeleccionReserva);
    seleccion.busqueda.set({ fechaInicio: '2099-01-10', fechaFin: '2099-01-12', modalidad: 'DIA' });
    seleccion.periodo.set({ fechaInicio: '2099-01-10', fechaFin: '2099-01-12', modalidad: 'DIA' });

    fixture = TestBed.createComponent(Catalogo);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.verify();
    vi.unstubAllGlobals();
  });

  it('muestra el pasillo junto al nombre solo en las carpas', () => {
    iniciar(null);

    const carpa = tarjeta('Carpa 4');
    expect(carpa.querySelector('.recurso__titulo')?.textContent).toContain('Pasillo 2');
    // No se repite en la línea de detalle
    expect(carpa.querySelector('.recurso__detalle')?.textContent).not.toContain('Pasillo');
    expect(carpa.querySelector('.recurso__detalle')?.textContent).toContain('Hasta 6 personas');

    expect(tarjeta('Sombrilla 7').querySelector('.recurso__pasillo')).toBeNull();
  });

  it('el resumen de elegidos también muestra el pasillo', () => {
    iniciar(null);

    (tarjeta('Carpa 4').querySelector('button') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(raiz().querySelector('.seleccion__lista')?.textContent).toContain('Carpa 4 · Pasillo 2');
  });

  it('en una reserva presencial los textos le hablan al personal', () => {
    iniciar(null);
    expect(raiz().textContent).toContain('¿Cuándo querés venir?');
    expect(raiz().textContent).not.toMatch(/paso \d/i); // los pasos son solo del mostrador

    TestBed.inject(SeleccionReserva).clienteMostrador.set({
      publicId: 'cl1',
      nombre: 'Ana',
      apellido: 'Prueba',
      dni: 30111222,
    } as never);
    fixture.detectChanges();

    const aviso = raiz().querySelector('.aviso__cliente')!.textContent!.replace(/\s+/g, ' ').trim();
    expect(aviso).toBe('Estás reservando para Ana Prueba · DNI 30.111.222');
    expect(raiz().textContent).toContain('Paso 2 de 3: elegí los recursos para el cliente.');
    expect(raiz().textContent).toContain('¿Para qué fechas es la reserva?');
    expect(raiz().textContent).not.toContain('¿Cuándo querés venir?');
  });

  it('sin mapa no muestra el botón', () => {
    iniciar(null);

    expect(botonMapa()).toBeUndefined();
  });

  it('si el mapa no carga no muestra el botón ni un error', () => {
    http.expectOne((r) => r.url.endsWith('/temporada')).flush(null, { status: 404, statusText: 'Not Found' });
    http.expectOne((r) => r.url.endsWith('/mapa')).flush({}, { status: 500, statusText: 'Error' });
    http.expectOne((r) => r.url.endsWith('/recursos/catalogo')).flush([CARPA]);
    fixture.detectChanges();

    expect(botonMapa()).toBeUndefined();
    expect(raiz().querySelector('[role="alert"]')).toBeNull();
  });

  it('con mapa, el botón abre el diálogo con el mapa', () => {
    const mapa: MapaBalneario = { url: 'https://img/mapa.jpg', descripcion: null, fechaSubida: '2026-12-09T10:00:00' };
    iniciar(mapa);

    botonMapa()!.click();

    expect(abrir).toHaveBeenCalledWith(MapaDialog, expect.objectContaining({ data: { mapa, movil: false } }));
  });
});
