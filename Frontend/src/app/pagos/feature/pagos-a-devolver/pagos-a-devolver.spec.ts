import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { environment } from '../../../core/environments/environment';
import { aIso, hoyIso } from '../../../core/utils/fechas';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { PagoADevolver } from '../../data-access/pago-a-devolver-model';
import { PagosADevolver } from './pagos-a-devolver';

const URL = `${environment.apiUrl}/pagos/a-devolver`;

// Acceso a los miembros protegidos que se prueban
interface Prueba {
  origen: { set(v: string): void };
  visibles(): PagoADevolver[];
  verEstado(e: string): void;
  pedirDevolucion(p: PagoADevolver): void;
  datos: { set(v: { fecha: string; monto: number | null; motivo: string }): void };
  errorFecha(): string | null;
  errorMonto(): string | null;
  errorMotivo(): boolean;
  formularioValido(): boolean;
  confirmar(): void;
  origenTexto(p: PagoADevolver): string;
  fechaMinima(): Date | null;
  fechaMaxima(): Date | null;
  fechaElegida(): Date | null;
  rangoFechas(): string;
  elegirFecha(f: Date | null): void;
  largoMotivo(): number;
  esParcial(): boolean;
  montoTexto(m: number | null, moneda?: string | null): string;
}

const ayer = (): string => {
  const d = new Date();
  d.setDate(d.getDate() - 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};

const pago = (cambios: Partial<PagoADevolver> = {}): PagoADevolver => ({
  publicId: 'p1',
  estado: 'PENDIENTE',
  motivo: 'PAGO_TARDIO',
  detalle: 'Llegó tarde',
  monto: 1500,
  moneda: 'ARS',
  metodoPago: 'MERCADO_PAGO',
  paymentIdMp: '999',
  fechaRegistro: `${ayer()}T10:00:00`,
  origen: 'RESERVA',
  origenPublicId: 'abcdef12-0000-0000-0000-000000000000',
  clienteNombre: 'Ana Paz',
  clienteEmail: 'ana@ejemplo.test',
  devolucion: null,
  ...cambios,
});

describe('PagosADevolver', () => {
  let fixture: ComponentFixture<PagosADevolver>;
  let prueba: Prueba;
  let http: HttpTestingController;
  let avisar: ReturnType<typeof vi.fn>;

  const pedidoDeLista = (): TestRequest => http.expectOne((r) => r.url === URL && r.method === 'GET');

  beforeEach(async () => {
    // El entorno de pruebas no trae matchMedia y el componente lo usa para saber si es celular
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: false, media: query, addListener() {}, removeListener() {}, addEventListener() {}, removeEventListener() {} }));
    avisar = vi.fn().mockResolvedValue(undefined);
    await TestBed.configureTestingModule({
      imports: [PagosADevolver],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: Dialogos, useValue: { avisar } }],
    }).compileComponents();

    fixture = TestBed.createComponent(PagosADevolver);
    prueba = fixture.componentInstance as unknown as Prueba;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http?.verify();
    vi.unstubAllGlobals();
  });

  it('al abrir carga los pendientes y los muestra', async () => {
    const req = pedidoDeLista();
    expect(req.request.params.get('estado')).toBe('PENDIENTE');
    req.flush([pago()]);
    await fixture.whenStable();

    const texto = fixture.nativeElement.textContent as string;
    expect(texto).toContain('Pago tardío');
    expect(texto).toContain('Reserva ABCDEF12');
    expect(texto).toContain('Desde el panel de Mercado Pago (pago 999)');
    expect(texto).toContain('Registrar devolución');
  });

  it('filtra por origen en el navegador', () => {
    pedidoDeLista().flush([
      pago({ publicId: 'r' }),
      pago({ publicId: 'q', origen: 'PEDIDO', motivo: 'CANCELACION_PEDIDO_PAGADO', paymentIdMp: null, metodoPago: 'EFECTIVO' }),
      pago({ publicId: 's', origen: null, origenPublicId: null, motivo: 'REFERENCIA_NO_COINCIDE' }),
    ]);

    prueba.origen.set('PEDIDO');
    expect(prueba.visibles().map((p) => p.publicId)).toEqual(['q']);
    prueba.origen.set('RESERVA');
    expect(prueba.visibles().map((p) => p.publicId)).toEqual(['r']);
    prueba.origen.set('TODOS');
    expect(prueba.visibles()).toHaveLength(3);
    expect(prueba.origenTexto(pago({ origen: null, origenPublicId: null }))).toBe('Sin reserva ni pedido asociado');
  });

  it('un monto que Mercado Pago no informó se muestra como tal', () => {
    pedidoDeLista().flush([]);
    expect(prueba.montoTexto(null)).toBe('Monto no informado');
  });

  it('Devueltos pide estado=DEVUELTO y muestra quién la registró', async () => {
    pedidoDeLista().flush([pago()]);
    prueba.verEstado('DEVUELTO');
    const req = pedidoDeLista();
    expect(req.request.params.get('estado')).toBe('DEVUELTO');
    req.flush([
      pago({
        estado: 'DEVUELTO',
        devolucion: { fecha: hoyIso(), monto: 1500, motivo: 'Devuelto desde el panel', registradaPor: 'gerente1', fechaRegistro: `${hoyIso()}T12:00:00` },
      }),
    ]);
    await fixture.whenStable();

    const texto = fixture.nativeElement.textContent as string;
    expect(texto).toContain('Devolución registrada');
    expect(texto).toContain('gerente1');
    expect(texto).not.toContain('Registrar devolución');
  });

  describe('formulario de devolución', () => {
    const p = pago();

    beforeEach(() => {
      pedidoDeLista().flush([p]);
      prueba.pedirDevolucion(p);
    });

    it('arranca con hoy y el monto del pago; sin motivo no se puede confirmar', () => {
      expect(prueba.errorFecha()).toBeNull();
      expect(prueba.errorMonto()).toBeNull();
      expect(prueba.formularioValido()).toBe(false);
      prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: 'Devuelto desde el panel' });
      expect(prueba.formularioValido()).toBe(true);
    });

    it('acepta una devolución parcial y la fecha del pago', () => {
      prueba.datos.set({ fecha: ayer(), monto: 500.5, motivo: 'Parcial acordada' });
      expect(prueba.formularioValido()).toBe(true);
    });

    it.each([
      ['monto mayor al del pago', { monto: 1500.01 }],
      ['monto 0', { monto: 0 }],
      ['monto vacío', { monto: null }],
      ['más de 2 decimales', { monto: 10.123 }],
    ])('rechaza %s', (_, cambio: { monto: number | null }) => {
      prueba.datos.set({ fecha: hoyIso(), motivo: 'Motivo válido', ...cambio });
      expect(prueba.errorMonto()).toBeTruthy();
      expect(prueba.formularioValido()).toBe(false);
    });

    it('rechaza una fecha futura o anterior al pago', () => {
      prueba.datos.set({ fecha: '2999-01-01', monto: 1500, motivo: 'Motivo válido' });
      expect(prueba.errorFecha()).toContain('futura');
      prueba.datos.set({ fecha: '2000-01-01', monto: 1500, motivo: 'Motivo válido' });
      expect(prueba.errorFecha()).toContain('anterior');
      expect(prueba.formularioValido()).toBe(false);
    });

    it('el calendario va desde el día en que entró el pago hasta hoy', () => {
      expect(aIso(prueba.fechaMinima()!)).toBe(ayer());
      expect(aIso(prueba.fechaMaxima()!)).toBe(hoyIso());
      expect(prueba.rangoFechas()).toContain('y hoy');
    });

    it('elegir un día en el calendario actualiza la fecha', () => {
      const [y, m, d] = ayer().split('-').map(Number);
      prueba.elegirFecha(new Date(y, m - 1, d));
      expect(aIso(prueba.fechaElegida()!)).toBe(ayer());
      expect(prueba.errorFecha()).toBeNull();
      prueba.datos.set({ fecha: ayer(), monto: 1500, motivo: 'Devuelto desde el panel' });
      expect(prueba.formularioValido()).toBe(true);
      prueba.elegirFecha(null);
      expect(prueba.errorFecha()).toContain('obligatoria');
    });

    it('cuenta el motivo sin los espacios de los extremos', () => {
      prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: '  hola mundo  ' });
      expect(prueba.largoMotivo()).toBe(10);
    });

    it('avisa cuando la devolución es parcial', () => {
      prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: '' });
      expect(prueba.esParcial()).toBe(false);
      prueba.datos.set({ fecha: hoyIso(), monto: 500, motivo: '' });
      expect(prueba.esParcial()).toBe(true);
    });

    it('rechaza un motivo corto', () => {
      prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: 'ok' });
      expect(prueba.errorMotivo()).toBe(true);
      expect(prueba.formularioValido()).toBe(false);
      prueba.confirmar();
      expect(http.match(`${URL}/p1/devolucion`)).toEqual([]);
    });

    it('confirmar manda el PUT con el motivo sin espacios y quita la tarjeta', () => {
      prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: '  Devuelto desde el panel  ' });
      prueba.confirmar();

      const req = http.expectOne(`${URL}/p1/devolucion`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ fecha: hoyIso(), monto: 1500, motivo: 'Devuelto desde el panel' });
      req.flush(pago({ estado: 'DEVUELTO' }));
      expect(prueba.visibles()).toEqual([]);
    });

    it('si otra persona ya la registró (409) avisa y recarga la lista', () => {
      prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: 'Devuelto desde el panel' });
      prueba.confirmar();

      http.expectOne(`${URL}/p1/devolucion`).flush(
        { message: 'La entidad ya existe: Este pago ya figura como devuelto' },
        { status: 409, statusText: 'Conflict' },
      );
      expect(avisar).toHaveBeenCalledWith('error', 'No se pudo registrar la devolución', expect.stringContaining('ya figura como devuelto'));
      pedidoDeLista().flush([]);
      expect(prueba.visibles()).toEqual([]);
    });
  });
});

