import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ProductoService } from './producto-service';

describe('ProductoService (foto)', () => {
  let service: ProductoService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ProductoService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('cambiarFoto manda un PUT multipart con la parte imagen', () => {
    service.cambiarFoto('p1', new File(['x'], 'cafe.png', { type: 'image/png' })).subscribe();

    const req = http.expectOne((r) => r.url.endsWith('/productos/p1/foto'));
    expect(req.request.method).toBe('PUT');
    expect(((req.request.body as FormData).get('imagen') as File).name).toBe('cafe.png');
    req.flush({});
  });

  it('quitarFoto manda un DELETE', () => {
    service.quitarFoto('p1').subscribe();
    http.expectOne((r) => r.method === 'DELETE' && r.url.endsWith('/productos/p1/foto')).flush(null);
  });
});
