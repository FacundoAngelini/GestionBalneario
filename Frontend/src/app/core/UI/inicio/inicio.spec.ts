import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { ImagenGaleria } from '../../../galeria/data-access/galeria-model';
import { Inicio } from './inicio';

const imagen = (n: number, portada = false, descripcion: string | null = null): ImagenGaleria => ({
  publicId: `id-${n}`,
  url: `https://res.cloudinary.com/demo/${n}.jpg`,
  descripcion,
  portada,
  fechaSubida: '2026-12-06T10:00:00',
});

describe('Inicio', () => {
  let fixture: ComponentFixture<Inicio>;
  let http: HttpTestingController;

  const raiz = () => fixture.nativeElement as HTMLElement;
  const hero = () => raiz().querySelector<HTMLImageElement>('.hero__imagen');
  const itemsGaleria = () => raiz().querySelectorAll('.galeria__item');
  const lista = () => http.expectOne((r) => r.method === 'GET' && r.url.endsWith('/galeria'));

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Inicio],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: AuthClient,
          useValue: { usuarioLogueado: signal(false), esCliente: () => false, esPersonal: () => false },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Inicio);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('mientras carga no muestra imagen en el hero', () => {
    expect(hero()).toBeNull();
    lista().flush([]);
  });

  it('usa la portada en el hero y muestra el resto en la galería', () => {
    lista().flush([imagen(1, true, 'Vista de las carpas'), imagen(2, false, 'El parador'), imagen(3)]);
    fixture.detectChanges();

    expect(hero()?.getAttribute('src')).toBe('https://res.cloudinary.com/demo/1.jpg');
    expect(hero()?.getAttribute('alt')).toBe('Vista de las carpas');
    expect(itemsGaleria().length).toBe(2);
    expect(raiz().querySelector('.galeria__pie')?.textContent).toContain('El parador');
  });

  it('sin descripción usa el texto alternativo genérico y no muestra pie', () => {
    lista().flush([imagen(1, true), imagen(2)]);
    fixture.detectChanges();

    expect(hero()?.getAttribute('alt')).toBe('Foto del balneario');
    expect(raiz().querySelector('.galeria__imagen')?.getAttribute('alt')).toBe('Foto del balneario');
    expect(raiz().querySelector('.galeria__pie')).toBeNull();
  });

  it('con la galería vacía muestra la portada de reemplazo y no la sección', () => {
    lista().flush([]);
    fixture.detectChanges();

    expect(hero()?.getAttribute('src')).toBe('/images/hero-playa.webp');
    expect(raiz().querySelector('.galeria')).toBeNull();
  });

  it('con solo la portada no muestra la sección de galería', () => {
    lista().flush([imagen(1, true)]);
    fixture.detectChanges();

    expect(hero()?.getAttribute('src')).toBe('https://res.cloudinary.com/demo/1.jpg');
    expect(raiz().querySelector('.galeria')).toBeNull();
  });

  it('si falla el pedido muestra la portada de reemplazo sin mensaje de error', () => {
    lista().flush('error', { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(hero()?.getAttribute('src')).toBe('/images/hero-playa.webp');
    expect(raiz().querySelector('.galeria')).toBeNull();
    expect(raiz().textContent).not.toContain('No se pudo');
  });

  it('si la imagen de portada no carga pasa a la de reemplazo', () => {
    lista().flush([imagen(1, true, 'Vista de las carpas')]);
    fixture.detectChanges();

    hero()!.dispatchEvent(new Event('error'));
    fixture.detectChanges();

    expect(hero()?.getAttribute('src')).toBe('/images/hero-playa.webp');
    expect(hero()?.getAttribute('alt')).toBe('Playa con sombrillas y mar en un día soleado');
  });
});
