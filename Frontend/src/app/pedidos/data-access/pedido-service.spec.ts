import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { PedidoService } from './pedido-service';

const URL = `${environment.apiUrl}/pedidos`;
const ID = 'a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d';
const LINEAS = [{ productoId: 'p1', cantidad: 2 }];

describe('PedidoService', () => {
  let servicio: PedidoService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(PedidoService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lista los pedidos del cliente en /pedidos/mios', () => {
    servicio.misPedidos().subscribe((lista) => expect(lista).toEqual([]));
    const req = http.expectOne(`${URL}/mios`);
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('pide un pedido por su publicId', () => {
    servicio.obtener(ID).subscribe();
    const req = http.expectOne(`${URL}/${ID}`);
    expect(req.request.method).toBe('GET');
    req.flush({});
  });

  it('lista sin filtros sin mandar parámetros', () => {
    servicio.listar().subscribe();
    const req = http.expectOne((r) => r.url === URL);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.keys()).toEqual([]);
    req.flush([]);
  });

  it('lista mandando solo los filtros presentes', () => {
    servicio.listar({ tipoPedido: 'MESA', estadoPedido: 'PENDIENTE_PAGO', fecha: '2026-12-09' }).subscribe();
    const req = http.expectOne((r) => r.url === URL);
    expect(req.request.params.get('tipoPedido')).toBe('MESA');
    expect(req.request.params.get('estadoPedido')).toBe('PENDIENTE_PAGO');
    expect(req.request.params.get('fecha')).toBe('2026-12-09');
    req.flush([]);
  });

  it('abre la cuenta de una mesa con la mesa en recursoPublicId', () => {
    const body = { tipoPedido: 'MESA' as const, recursoPublicId: 'mesa-1', pedidos: LINEAS };
    servicio.crearMesa(body).subscribe();
    const req = http.expectOne(`${URL}/mesa`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(body);
    req.flush({});
  });

  it('crea el pedido online con el cliente', () => {
    const body = { tipoPedido: 'CARPA' as const, recursoPublicId: 'carpa-1', clienteId: 'c1', pedidos: LINEAS };
    servicio.crearOnline(body).subscribe();
    const req = http.expectOne(`${URL}/lugar/online`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(body);
    req.flush({});
  });

  it('crea el pedido para llevar que paga ahora con el medio de pago', () => {
    const body = { tipoPedido: 'SOMBRILLA' as const, recursoPublicId: 's1', pedidos: LINEAS, metodoPago: 'EFECTIVO' as const };
    servicio.crearPresencial(body).subscribe((r) => expect(r.ticket).not.toBeNull());
    const req = http.expectOne(`${URL}/lugar/presencial`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(body);
    req.flush({ pedido: {}, ticket: {} });
  });

  it('crea el pedido para llevar que paga al entregar sin medio de pago', () => {
    servicio
      .crearPresencial({ tipoPedido: 'CARPA', recursoPublicId: 'carpa-1', pedidos: LINEAS, pagaAlEntregar: true })
      .subscribe((r) => expect(r.ticket).toBeNull());
    const req = http.expectOne(`${URL}/lugar/presencial`);
    expect(req.request.body.pagaAlEntregar).toBe(true);
    expect('metodoPago' in req.request.body).toBe(false);
    req.flush({ pedido: {}, ticket: null });
  });

  it('agrega un producto a la cuenta', () => {
    servicio.agregarDetalle(ID, { productoId: 'p1', cantidad: 1 }).subscribe();
    const req = http.expectOne(`${URL}/${ID}/detalles`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ productoId: 'p1', cantidad: 1 });
    req.flush({});
  });

  it('quita una línea por el publicId del detalle', () => {
    servicio.quitarDetalle('d1').subscribe();
    const req = http.expectOne(`${URL}/detalles/d1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('pide las listas de cocina y de reparto', () => {
    servicio.cocina().subscribe();
    servicio.reparto().subscribe();
    expect(http.expectOne(`${URL}/cocina`).request.method).toBe('GET');
    expect(http.expectOne(`${URL}/reparto`).request.method).toBe('GET');
  });

  it('pide los entregados de hoy', () => {
    servicio.entregadosDeHoy().subscribe();
    expect(http.expectOne(`${URL}/entregados`).request.method).toBe('GET');
  });

  it('pide únicamente pedidos de mesa listos', () => {
    servicio.pedidosMesaListos().subscribe();
    const req = http.expectOne(`${URL}/mesas/pedidos-listos`);
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it.each([
    ['marcarPreparando', 'preparando'],
    ['marcarListo', 'listo'],
    ['marcarEntregado', 'entregado'],
  ] as const)('%s hace PATCH a /%s', (metodo, ruta) => {
    servicio[metodo](ID).subscribe();
    const req = http.expectOne(`${URL}/${ID}/${ruta}`);
    expect(req.request.method).toBe('PATCH');
    req.flush({});
  });

  it('cancela un pedido sin pagar', () => {
    servicio.cancelar(ID).subscribe();
    const req = http.expectOne(`${URL}/${ID}/cancelar`);
    expect(req.request.method).toBe('PATCH');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('cancela un pedido pagado con el motivo', () => {
    servicio.cancelarPagado(ID, 'El cliente se fue').subscribe();
    const req = http.expectOne(`${URL}/${ID}/cancelar-pagado`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ motivo: 'El cliente se fue' });
    req.flush(null, { status: 204, statusText: 'No Content' });
  });
});
