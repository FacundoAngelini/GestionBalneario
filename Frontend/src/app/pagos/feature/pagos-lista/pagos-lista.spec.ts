import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { ROLES } from '../../../auth/data-access/roles.constants';
import { environment } from '../../../core/environments/environment';
import { FiltrosPagos, Pagina, PagoResumen } from '../../data-access/pago-model';
import { PagosLista } from './pagos-lista';

const URL = `${environment.apiUrl}/pagos`;

interface Prueba {
  filtros: { set(v: FiltrosPagos): void; update(fn: (f: FiltrosPagos) => FiltrosPagos): void };
  irAPagina(p: number): void;
  fechasInvalidas(): boolean;
  eligeTipo(): boolean;
  alcance(): string | null;
  limpiarFiltros(): void;
  elegirFecha(campo: 'fechaDesde' | 'fechaHasta', f: Date | null): void;
}

const fila = (cambios: Partial<PagoResumen> = {}): PagoResumen => ({
  publicId: 'pago-1',
  tipo: 'RESERVA',
  monto: 30000,
  descuento: 0,
  metodoPago: 'EFECTIVO',
  estadoPago: 'PAGADO',
  fechaPago: '2026-12-08',
  origenPublicId: 'abcdef12-0000-0000-0000-000000000000',
  clienteNombre: 'Ana Paz',
  cobradoPor: 'cajero1',
  estadoDevolucion: 'NINGUNA',
  ...cambios,
});

const pagina = (contenido: PagoResumen[], numero = 0, totalPaginas = 1): Pagina<PagoResumen> => ({
  contenido,
  pagina: numero,
  tamanio: 20,
  totalElementos: contenido.length + numero * 20,
  totalPaginas,
});

describe('PagosLista', () => {
  let fixture: ComponentFixture<PagosLista>;
  let prueba: Prueba;
  let http: HttpTestingController;

  const crear = async (roles: string[]) => {
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: false, media: query, addListener() {}, removeListener() {}, addEventListener() {}, removeEventListener() {} }));
    await TestBed.configureTestingModule({
      imports: [PagosLista],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthClient, useValue: { tieneAlgunRol: (g: readonly string[]) => g.some((r) => roles.includes(r)) } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(PagosLista);
    prueba = fixture.componentInstance as unknown as Prueba;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges(); // corre el effect que pide la primera página
  };

  const pedido = (): TestRequest => http.expectOne((r) => r.url === URL && r.method === 'GET');

  afterEach(() => {
    http?.verify();
    vi.unstubAllGlobals();
  });

  it('al abrir pide la primera página sin filtros y muestra los pagos', async () => {
    await crear([ROLES.GERENTE]);
    const req = pedido();
    expect(req.request.params.get('pagina')).toBe('0');
    expect(req.request.params.has('tipo')).toBe(false);
    req.flush(pagina([fila(), fila({ publicId: 'pago-2', tipo: 'PEDIDO', estadoPago: 'ANULADO', estadoDevolucion: 'PENDIENTE' })]));
    fixture.detectChanges();
    await fixture.whenStable();

    const texto = fixture.nativeElement.textContent as string;
    expect(texto).toContain('2 pagos');
    expect(texto).toContain('ABCDEF12');
    expect(texto).toContain('Aprobado');
    expect(texto).toContain('Anulado');
    expect(texto).toContain('A devolver');
    expect(fixture.nativeElement.querySelector('#tipo')).not.toBeNull();
  });

  it('administración no elige el tipo: el backend le fija reservas', async () => {
    await crear([ROLES.ADMINISTRACION]);
    pedido().flush(pagina([]));
    fixture.detectChanges();
    expect(prueba.eligeTipo()).toBe(false);
    expect(prueba.alcance()).toBe('Pagos de reservas');
    expect(fixture.nativeElement.querySelector('#tipo')).toBeNull();
  });

  it('el cajero ve el alcance de pedidos', async () => {
    await crear([ROLES.CAJERO]);
    pedido().flush(pagina([]));
    expect(prueba.alcance()).toBe('Pagos de pedidos');
  });

  it('cambiar un filtro vuelve a la primera página y lo manda', async () => {
    await crear([ROLES.ADMIN]);
    pedido().flush(pagina([fila()], 0, 3));
    prueba.irAPagina(1);
    expect(pedido().request.params.get('pagina')).toBe('1');

    prueba.filtros.update((f) => ({ ...f, estado: 'DEVUELTO', metodo: 'MERCADO_PAGO' }));
    fixture.detectChanges();
    const req = pedido();
    expect(req.request.params.get('pagina')).toBe('0');
    expect(req.request.params.get('estado')).toBe('DEVUELTO');
    expect(req.request.params.get('metodo')).toBe('MERCADO_PAGO');
    req.flush(pagina([]));
  });

  it('no pide una página fuera de rango', async () => {
    await crear([ROLES.ADMIN]);
    pedido().flush(pagina([fila()], 0, 2));
    prueba.irAPagina(-1);
    prueba.irAPagina(2);
    http.expectNone((r) => r.url === URL);
    prueba.irAPagina(1);
    pedido().flush(pagina([fila()], 1, 2));
  });

  it('con las fechas al revés avisa y no pide nada', async () => {
    await crear([ROLES.ADMIN]);
    pedido().flush(pagina([]));
    prueba.elegirFecha('fechaDesde', new Date(2026, 11, 10));
    fixture.detectChanges();
    pedido().flush(pagina([]));
    prueba.elegirFecha('fechaHasta', new Date(2026, 11, 1));
    fixture.detectChanges();
    expect(prueba.fechasInvalidas()).toBe(true);
    http.expectNone((r) => r.url === URL);
    expect(fixture.nativeElement.textContent).toContain('no puede ser posterior');

    prueba.limpiarFiltros();
    fixture.detectChanges();
    expect(pedido().request.params.has('fechaDesde')).toBe(false);
  });

  it('un 403 muestra un mensaje claro', async () => {
    await crear([ROLES.CAJERO]);
    pedido().flush({}, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No tenés permiso para ver estos pagos.');
  });
});
