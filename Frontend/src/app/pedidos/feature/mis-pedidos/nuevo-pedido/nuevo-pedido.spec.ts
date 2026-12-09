import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../../core/environments/environment';
import { Producto } from '../../../../productos/data-access/producto-model';
import { irAMercadoPago } from '../../../../reservas/feature/confirmar-solicitud/confirmar-solicitud';
import { Dialogos } from '../../../../shared/mensaje-dialog/dialogos';
import { ErroresPedido } from '../../../data-access/errores-pedido';
import { LugarPedido } from '../pedido-cliente';
import { pedidoDePrueba } from '../pedido-de-prueba';
import { NuevoPedido } from './nuevo-pedido';

const URL_ONLINE = `${environment.apiUrl}/pedidos/lugar/online`;
const LICUADO: Producto = {
  publicId: 'p1',
  nombre: 'Licuado',
  precio: 5000,
  categoria: 'BEBIDAS_FRIAS',
  productoDisponible: true,
};
const CARPA: LugarPedido = { publicId: 'c12', nombre: 'Carpa 12', tipo: 'CARPA' };
const SOMBRILLA: LugarPedido = { publicId: 's3', nombre: 'Sombrilla 3', tipo: 'SOMBRILLA' };

describe('NuevoPedido', () => {
  let fixture: ComponentFixture<NuevoPedido>;
  let http: HttpTestingController;
  let raiz: HTMLElement;
  const mostrar = vi.fn().mockResolvedValue(undefined);
  const avisar = vi.fn().mockResolvedValue(undefined);

  beforeEach(() => {
    mostrar.mockClear();
    avisar.mockClear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ErroresPedido, useValue: { mostrar } },
        { provide: Dialogos, useValue: { avisar } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
  });

  function abrir(lugares: LugarPedido[], clienteId: string | null = 'cli-1') {
    fixture = TestBed.createComponent(NuevoPedido);
    fixture.componentRef.setInput('productos', [LICUADO]);
    fixture.componentRef.setInput('lugares', lugares);
    fixture.componentRef.setInput('clienteId', clienteId);
    fixture.detectChanges();
    raiz = fixture.nativeElement as HTMLElement;
  }

  const botonCon = (texto: string) =>
    [...raiz.querySelectorAll('button')].find((b) => b.textContent?.includes(texto)) as HTMLButtonElement | undefined;

  function agregarLicuadoYAbrirCarrito(veces = 1) {
    (raiz.querySelector('button[aria-label="Agregar Licuado"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    for (let i = 1; i < veces; i++) {
      (raiz.querySelector('button[aria-label="Agregar uno de Licuado"]') as HTMLButtonElement).click();
      fixture.detectChanges();
    }
    botonCon('Ver pedido')!.click();
    fixture.detectChanges();
  }

  it('sin lugares para pedir avisa que hace falta una reserva confirmada y no deja agregar', () => {
    abrir([]);
    expect(raiz.textContent).toContain('reserva confirmada');
    expect((raiz.querySelector('button[aria-label="Agregar Licuado"]') as HTMLButtonElement).disabled).toBe(true);
  });

  it('con un solo lugar queda elegido y manda el pedido exacto; después va a Mercado Pago', () => {
    const abrirMp = vi.spyOn(irAMercadoPago, 'abrir').mockImplementation(() => undefined);
    abrir([CARPA]);
    agregarLicuadoYAbrirCarrito(2);
    expect(raiz.textContent).toContain('Carpa 12');

    const pagar = botonCon('con Mercado Pago')!;
    expect(pagar.textContent).toContain('$');
    pagar.click();
    // Doble clic: no sale un segundo pedido
    pagar.click();
    const req = http.expectOne(URL_ONLINE);
    expect(req.request.body).toEqual({
      tipoPedido: 'CARPA',
      recursoPublicId: 'c12',
      clienteId: 'cli-1',
      pedidos: [{ productoId: 'p1', cantidad: 2 }],
    });
    req.flush(pedidoDePrueba({ linkPago: 'https://mp.test/pagar' }));
    expect(abrirMp).toHaveBeenCalledWith('https://mp.test/pagar');
  });

  it('con varios lugares hay que elegir uno antes de pagar', () => {
    abrir([CARPA, SOMBRILLA]);
    agregarLicuadoYAbrirCarrito();
    expect(botonCon('con Mercado Pago')!.disabled).toBe(true);
    expect(raiz.textContent).toContain('Elegí tu carpa o sombrilla');

    const radio = [...raiz.querySelectorAll('input[type="radio"]')].find(
      (r) => (r as HTMLInputElement).value === 's3',
    ) as HTMLInputElement;
    radio.click();
    fixture.detectChanges();
    expect(botonCon('con Mercado Pago')!.disabled).toBe(false);
    botonCon('con Mercado Pago')!.click();
    const req = http.expectOne(URL_ONLINE);
    expect(req.request.body.tipoPedido).toBe('SOMBRILLA');
    expect(req.request.body.recursoPublicId).toBe('s3');
    req.flush(pedidoDePrueba({ linkPago: null }));
  });

  it('sin cliente identificado no deja pagar', () => {
    abrir([CARPA], null);
    agregarLicuadoYAbrirCarrito();
    expect(botonCon('con Mercado Pago')!.disabled).toBe(true);
  });

  it('si el backend no devuelve el link, avisa y emite el pedido creado', () => {
    const abrirMp = vi.spyOn(irAMercadoPago, 'abrir').mockImplementation(() => undefined);
    abrir([CARPA]);
    const emitidos: unknown[] = [];
    fixture.componentInstance.creadoSinLink.subscribe((p) => emitidos.push(p));
    agregarLicuadoYAbrirCarrito();
    botonCon('con Mercado Pago')!.click();
    http.expectOne(URL_ONLINE).flush(pedidoDePrueba({ linkPago: null }));
    expect(abrirMp).not.toHaveBeenCalled();
    expect(avisar).toHaveBeenCalled();
    expect(emitidos.length).toBe(1);
  });

  it('un error del backend se muestra y deja el carrito como estaba', () => {
    abrir([CARPA]);
    agregarLicuadoYAbrirCarrito();
    botonCon('con Mercado Pago')!.click();
    http.expectOne(URL_ONLINE).flush(
      { message: 'No se puede realizar esta acción: Para pedir a esta carpa o sombrilla necesitás una reserva confirmada' },
      { status: 422, statusText: 'Unprocessable' },
    );
    fixture.detectChanges();
    expect(mostrar).toHaveBeenCalledWith(expect.objectContaining({ status: 422 }), 'crear');
    expect(botonCon('con Mercado Pago')!.disabled).toBe(false);
  });

  it('quitar la única línea cierra el carrito', () => {
    abrir([CARPA]);
    agregarLicuadoYAbrirCarrito();
    (raiz.querySelector('button[aria-label="Quitar Licuado"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(raiz.querySelector('.carrito')).toBeNull();
  });
});
