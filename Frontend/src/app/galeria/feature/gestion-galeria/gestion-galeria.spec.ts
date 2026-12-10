import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { ImagenGaleria } from '../../data-access/galeria-model';
import { GestionGaleria } from './gestion-galeria';

const imagen = (n: number, portada = false): ImagenGaleria => ({
  publicId: `id-${n}`,
  url: `https://res.cloudinary.com/demo/${n}.jpg`,
  descripcion: n === 1 ? 'Vista de las carpas' : null,
  portada,
  fechaSubida: '2026-12-06T10:00:00',
});

describe('GestionGaleria', () => {
  let fixture: ComponentFixture<GestionGaleria>;
  let http: HttpTestingController;
  let confirmar: ReturnType<typeof vi.fn>;

  const raiz = () => fixture.nativeElement as HTMLElement;
  const lista = () => http.expectOne((r) => r.method === 'GET' && r.url.endsWith('/galeria'));

  beforeEach(async () => {
    confirmar = vi.fn().mockResolvedValue(true);
    await TestBed.configureTestingModule({
      imports: [GestionGaleria],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: Dialogos, useValue: { confirmar, avisar: vi.fn().mockResolvedValue(undefined) } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(GestionGaleria);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  it('muestra las imágenes con la portada marcada y el contador', () => {
    lista().flush([imagen(1, true), imagen(2)]);
    fixture.detectChanges();

    expect(raiz().textContent).toContain('2/20 imágenes');
    expect(raiz().querySelectorAll('.galeria__item').length).toBe(2);
    expect(raiz().querySelector('.galeria__item--portada img')?.getAttribute('alt')).toBe('Vista de las carpas');
    expect(raiz().querySelector('.galeria__item--portada')?.textContent).not.toContain('Marcar como portada');
  });

  it('con 20 imágenes no deja agregar otra', () => {
    lista().flush(Array.from({ length: 20 }, (_, i) => imagen(i + 1, i === 0)));
    fixture.detectChanges();

    expect(raiz().textContent).toContain('Quitá una para agregar otra');
    expect(raiz().querySelector('app-subir-imagen')).toBeNull();
  });

  it('una descripción de más de 150 caracteres muestra el error', () => {
    lista().flush([]);
    fixture.detectChanges();

    const campo = raiz().querySelector('#descripcion') as HTMLInputElement;
    campo.value = 'a'.repeat(151);
    campo.dispatchEvent(new Event('input'));
    campo.dispatchEvent(new Event('blur')); // mat-error se muestra con el campo tocado
    fixture.detectChanges();

    expect(raiz().querySelector('mat-error')?.textContent).toContain('La descripción no puede superar los 150 caracteres.');
    expect(raiz().querySelector('app-subir-imagen')).not.toBeNull();
  });

  it('los espacios de las puntas no cuentan para el límite', () => {
    lista().flush([]);
    fixture.detectChanges();

    const campo = raiz().querySelector('#descripcion') as HTMLInputElement;
    campo.value = `  ${'a'.repeat(150)}  `;
    campo.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(raiz().textContent).not.toContain('no puede superar');
  });

  it('marcar como portada llama al backend y recarga', async () => {
    lista().flush([imagen(1, true), imagen(2)]);
    fixture.detectChanges();

    const boton = Array.from(raiz().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Marcar como portada'),
    ) as HTMLButtonElement;
    boton.click();

    http.expectOne((r) => r.method === 'PATCH' && r.url.endsWith('/galeria/id-2/portada')).flush(imagen(2, true));
    await fixture.whenStable();
    lista().flush([imagen(2, true), imagen(1)]);
  });

  it('quitar pide confirmación antes de borrar', async () => {
    lista().flush([imagen(1, true)]);
    fixture.detectChanges();
    confirmar.mockResolvedValue(false);

    (raiz().querySelector('[aria-label^="Quitar"]') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(confirmar).toHaveBeenCalled();
    http.expectNone((r) => r.method === 'DELETE');
  });
});
