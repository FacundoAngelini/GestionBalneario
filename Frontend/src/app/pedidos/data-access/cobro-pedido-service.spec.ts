import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { CobroPedidoService } from './cobro-pedido-service';

const URL = `${environment.apiUrl}/pedidos`;

describe('CobroPedidoService', () => {
  let servicio: CobroPedidoService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(CobroPedidoService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('cobra una mesa con el medio elegido', () => {
    servicio.cobrarMesa('p1', 'MERCADO_PAGO').subscribe();
    const req = http.expectOne(`${URL}/p1/cobrar-mesa`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ metodoPago: 'MERCADO_PAGO' });
    req.flush({});
  });

  it('cobra en efectivo sin mandar porcentaje ni monto', () => {
    servicio.cobrarEfectivo('p1').subscribe();
    const req = http.expectOne(`${URL}/p1/cobrar-efectivo`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({});
    req.flush({});
  });

  it('cobra con posnet sin mandar importes', () => {
    servicio.cobrarPosnet('p1').subscribe();
    const req = http.expectOne(`${URL}/p1/cobrar-posnet`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({});
    req.flush({});
  });

  it('pide el cierre de un día', () => {
    servicio.cierreDelDia('2026-12-10').subscribe();
    const req = http.expectOne(`${environment.apiUrl}/pagos/cierre?fecha=2026-12-10`);
    expect(req.request.method).toBe('GET');
    req.flush({});
  });

  it('pide al servidor la cotización de efectivo sin enviar importes', () => {
    servicio.cotizarEfectivo('p1').subscribe();
    const req = http.expectOne(`${URL}/p1/cotizacion-efectivo`);
    expect(req.request.method).toBe('GET');
    expect(req.request.body).toBeNull();
    req.flush({ subtotal: 1000, descuentoPorcentaje: 10, descuentoMonto: 100, total: 900 });
  });

  it('pide el ticket para reimprimir', () => {
    servicio.ticket('p1').subscribe();
    const req = http.expectOne(`${URL}/p1/ticket`);
    expect(req.request.method).toBe('GET');
    req.flush({});
  });

  it('pide el pago del pedido', () => {
    servicio.pagoDelPedido('p1').subscribe();
    const req = http.expectOne(`${environment.apiUrl}/pagos/pedido/p1`);
    expect(req.request.method).toBe('GET');
    req.flush({});
  });
});
