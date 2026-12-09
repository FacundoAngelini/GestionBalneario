import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { ReservaService } from './reserva-service';

const URL_RESERVAS = `${environment.apiUrl}/reservas`;

describe('ReservaService', () => {
  let service: ReservaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ReservaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('checkoutOnline crea la reserva con el link de Mercado Pago', () => {
    const pedido = {
      clientePublicId: 'c1',
      fechaInicio: '2026-12-10',
      fechaFin: '2026-12-10',
      modalidad: 'DIA' as const,
      recursosPublicIds: ['r1'],
    };
    service.checkoutOnline(pedido).subscribe();
    const req = http.expectOne(`${URL_RESERVAS}/checkout-online`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(pedido);
    req.flush({});
  });

  it('registrarCobro manda el medio de pago elegido', () => {
    service.registrarCobro('r1', 'TARJETA').subscribe();
    const req = http.expectOne(`${URL_RESERVAS}/r1/cobro`);
    expect(req.request.body).toEqual({ metodoPago: 'TARJETA' });
    req.flush({});
  });

  it('resolverRevision manda el motivo', () => {
    service.resolverRevision('r1', 'Se devolvió el pago').subscribe();
    const req = http.expectOne(`${URL_RESERVAS}/r1/revision/resolver`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ motivo: 'Se devolvió el pago' });
    req.flush({});
  });
});
