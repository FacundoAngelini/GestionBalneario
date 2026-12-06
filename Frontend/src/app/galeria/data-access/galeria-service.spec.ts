import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { GaleriaService } from './galeria-service';

describe('GaleriaService', () => {
  let service: GaleriaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(GaleriaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sube la imagen en multipart con la parte imagen y la descripción', () => {
    const archivo = new File(['x'], 'playa.jpg', { type: 'image/jpeg' });
    service.subir(archivo, 'Atardecer').subscribe();

    const req = http.expectOne((r) => r.url.endsWith('/galeria'));
    expect(req.request.method).toBe('POST');
    const cuerpo = req.request.body as FormData;
    expect(cuerpo).toBeInstanceOf(FormData);
    expect((cuerpo.get('imagen') as File).name).toBe('playa.jpg');
    expect(cuerpo.get('descripcion')).toBe('Atardecer');
    // Sin Content-Type fijo: lo arma el navegador con el boundary
    expect(req.request.headers.has('Content-Type')).toBe(false);
    req.flush({});
  });

  it('sin descripción no manda esa parte', () => {
    service.subir(new File(['x'], 'playa.jpg'), '').subscribe();
    const req = http.expectOne((r) => r.url.endsWith('/galeria'));
    expect((req.request.body as FormData).has('descripcion')).toBe(false);
    req.flush({});
  });

  it('quita y marca portada por publicId', () => {
    service.quitar('abc').subscribe();
    http.expectOne((r) => r.method === 'DELETE' && r.url.endsWith('/galeria/abc')).flush(null);

    service.marcarPortada('abc').subscribe();
    http.expectOne((r) => r.method === 'PATCH' && r.url.endsWith('/galeria/abc/portada')).flush({});
  });
});
