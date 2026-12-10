import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MapaBalneario } from './mapa-model';
import { MapaService } from './mapa-service';

describe('MapaService', () => {
  let service: MapaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(MapaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('obtiene el mapa', () => {
    const mapa: MapaBalneario = { url: 'https://img/mapa.jpg', descripcion: null, fechaSubida: '2026-12-09T10:00:00' };
    let recibido: MapaBalneario | null | undefined;
    service.obtener().subscribe((m) => (recibido = m));

    const req = http.expectOne((r) => r.url.endsWith('/mapa'));
    expect(req.request.method).toBe('GET');
    req.flush(mapa);

    expect(recibido).toEqual(mapa);
  });

  it('sin mapa (204) devuelve null', () => {
    let recibido: MapaBalneario | null | undefined;
    service.obtener().subscribe((m) => (recibido = m));

    http.expectOne((r) => r.url.endsWith('/mapa')).flush(null, { status: 204, statusText: 'No Content' });

    expect(recibido).toBeNull();
  });

  it('reemplaza con PUT multipart con la parte imagen y la descripción', () => {
    const archivo = new File(['x'], 'mapa.png', { type: 'image/png' });
    service.reemplazar(archivo, 'Pasillos').subscribe();

    const req = http.expectOne((r) => r.url.endsWith('/mapa'));
    expect(req.request.method).toBe('PUT');
    const cuerpo = req.request.body as FormData;
    expect((cuerpo.get('imagen') as File).name).toBe('mapa.png');
    expect(cuerpo.get('descripcion')).toBe('Pasillos');
    expect(req.request.headers.has('Content-Type')).toBe(false);
    req.flush({});
  });

  it('sin descripción no manda esa parte', () => {
    service.reemplazar(new File(['x'], 'mapa.png'), '').subscribe();

    const req = http.expectOne((r) => r.url.endsWith('/mapa'));
    expect((req.request.body as FormData).has('descripcion')).toBe(false);
    req.flush({});
  });

  it('quita con DELETE', () => {
    service.quitar().subscribe();

    const req = http.expectOne((r) => r.url.endsWith('/mapa'));
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });
});
