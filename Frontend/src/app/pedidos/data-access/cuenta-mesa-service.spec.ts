import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { CuentaMesaService } from './cuenta-mesa-service';

const URL = `${environment.apiUrl}/pedidos`;

describe('CuentaMesaService', () => {
  let servicio: CuentaMesaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(CuentaMesaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lista las mesas', () => {
    servicio.listarMesas().subscribe();
    const req = http.expectOne(`${environment.apiUrl}/recursos-mesas`);
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('pide la cuenta abierta de una mesa por número', () => {
    servicio.cuentaAbierta(12).subscribe();
    const req = http.expectOne(`${URL}/mesa/12`);
    expect(req.request.method).toBe('GET');
    req.flush({});
  });

  it('cierra y reabre la cuenta con PATCH', () => {
    servicio.cerrarCuenta('p1').subscribe();
    servicio.reabrirCuenta('p1').subscribe();
    expect(http.expectOne(`${URL}/p1/cerrar-cuenta`).request.method).toBe('PATCH');
    expect(http.expectOne(`${URL}/p1/reabrir-cuenta`).request.method).toBe('PATCH');
  });

  it('pide el historial sin fecha', () => {
    servicio.historial(3).subscribe();
    const req = http.expectOne((r) => r.url === `${URL}/mesa/3/historial`);
    expect(req.request.params.has('fecha')).toBe(false);
    req.flush([]);
  });

  it('pide el historial de una fecha', () => {
    servicio.historial(3, '2026-12-02').subscribe();
    const req = http.expectOne((r) => r.url === `${URL}/mesa/3/historial`);
    expect(req.request.params.get('fecha')).toBe('2026-12-02');
    req.flush([]);
  });
});
