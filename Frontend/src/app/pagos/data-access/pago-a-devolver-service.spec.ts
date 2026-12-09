import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { PagoADevolverService } from './pago-a-devolver-service';

const URL = `${environment.apiUrl}/pagos/a-devolver`;

describe('PagoADevolverService', () => {
  let servicio: PagoADevolverService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(PagoADevolverService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it.each(['PENDIENTE', 'DEVUELTO'] as const)('lista con estado=%s', (estado) => {
    servicio.listar(estado).subscribe();
    const req = http.expectOne((r) => r.url === URL);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('estado')).toBe(estado);
    req.flush([]);
  });

  it('registra la devolución con PUT y el body esperado', () => {
    const datos = { fecha: '2026-12-08', monto: 1500, motivo: 'Devuelto desde el panel' };
    servicio.registrarDevolucion('abc', datos).subscribe();
    const req = http.expectOne(`${URL}/abc/devolucion`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual(datos);
    req.flush({});
  });

  it('el cliente pide las suyas a /mios, sin parámetros (el backend lo toma del token)', () => {
    servicio.misDevoluciones().subscribe();
    const req = http.expectOne(`${URL}/mios`);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.keys()).toEqual([]);
    req.flush([]);
  });
});
