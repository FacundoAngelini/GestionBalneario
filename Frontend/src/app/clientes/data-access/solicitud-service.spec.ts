import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { SolicitudService } from './solicitud-service';

const URL = `${environment.apiUrl}/clientes/solicitudes`;

describe('SolicitudService', () => {
  let servicio: SolicitudService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(SolicitudService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it.each(['PENDIENTE', 'APROBADA', 'RECHAZADA'] as const)('lista con estado=%s y sin tipo', (estado) => {
    servicio.listar(estado).subscribe();
    const req = http.expectOne((r) => r.url === URL);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('estado')).toBe(estado);
    expect(req.request.params.has('tipo')).toBe(false);
    req.flush([]);
  });

  it('filtra por tipo si se lo pasa', () => {
    servicio.listar('PENDIENTE', 'REACTIVACION').subscribe();
    const req = http.expectOne((r) => r.url === URL);
    expect(req.request.params.get('tipo')).toBe('REACTIVACION');
    req.flush([]);
  });

  it('aprueba con PUT', () => {
    servicio.aprobar('abc').subscribe();
    const req = http.expectOne(`${URL}/abc/aprobar`);
    expect(req.request.method).toBe('PUT');
    req.flush({});
  });

  it('pide la foto del DNI como blob, con el lado en la ruta', () => {
    let recibida: Blob | undefined;
    servicio.foto('abc', 'DORSO').subscribe((b) => (recibida = b));
    const req = http.expectOne(`${URL}/abc/fotos/DORSO`);
    expect(req.request.method).toBe('GET');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob([new Uint8Array([1, 2])], { type: 'image/png' }));
    expect(recibida?.size).toBe(2);
  });

  it('rechaza con PUT y el motivo en el body', () => {
    servicio.rechazar('abc', 'Deuda pendiente').subscribe();
    const req = http.expectOne(`${URL}/abc/rechazar`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ motivo: 'Deuda pendiente' });
    req.flush({});
  });
});
