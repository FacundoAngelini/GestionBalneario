import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { environment } from '../../../core/environments/environment';
import { aIso, hoyIso } from '../../../core/utils/fechas';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { PagoADevolver } from '../../data-access/pago-a-devolver-model';
import { FormularioDevolucion } from './formulario-devolucion';

const URL = `${environment.apiUrl}/pagos/a-devolver`;

// Acceso a los miembros protegidos que se prueban
interface Prueba {
  datos: { set(v: { fecha: string; monto: number | null; motivo: string }): void };
  errorFecha(): string | null;
  errorMonto(): string | null;
  errorMotivo(): boolean;
  formularioValido(): boolean;
  confirmar(): void;
  descartar(): void;
  fechaMinima(): Date | null;
  fechaMaxima(): Date | null;
  fechaElegida(): Date | null;
  rangoFechas(): string;
  elegirFecha(f: Date | null): void;
  largoMotivo(): number;
  esParcial(): boolean;
}

const ayer = (): string => {
  const d = new Date();
  d.setDate(d.getDate() - 1);
  return aIso(d);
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

/** Formulario compartido de registrar devolución (C.6b, extraído en C.7): mismas validaciones que el backend. */
describe('FormularioDevolucion', () => {
  let fixture: ComponentFixture<FormularioDevolucion>;
  let prueba: Prueba;
  let http: HttpTestingController;
  let avisar: ReturnType<typeof vi.fn>;
  let registrada: ReturnType<typeof vi.fn<(v: PagoADevolver) => void>>;
  let fallida: ReturnType<typeof vi.fn<() => void>>;
  let cancelada: ReturnType<typeof vi.fn<() => void>>;

  beforeEach(async () => {
    // El entorno de pruebas no trae matchMedia y el componente lo usa para saber si es celular
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: false, media: query, addListener() {}, removeListener() {}, addEventListener() {}, removeEventListener() {} }));
    avisar = vi.fn().mockResolvedValue(undefined);
    await TestBed.configureTestingModule({
      imports: [FormularioDevolucion],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: Dialogos, useValue: { avisar } }],
    }).compileComponents();

    fixture = TestBed.createComponent(FormularioDevolucion);
    fixture.componentRef.setInput('pago', pago());
    registrada = vi.fn<(v: PagoADevolver) => void>();
    fallida = vi.fn<() => void>();
    cancelada = vi.fn<() => void>();
    fixture.componentInstance.registrada.subscribe((v) => registrada(v));
    fixture.componentInstance.fallida.subscribe(() => fallida());
    fixture.componentInstance.cancelada.subscribe(() => cancelada());
    fixture.detectChanges();
    prueba = fixture.componentInstance as unknown as Prueba;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http?.verify();
    vi.unstubAllGlobals();
  });

  it('arranca con hoy y el monto del pago; sin motivo no se puede confirmar', () => {
    expect(prueba.errorFecha()).toBeNull();
    expect(prueba.errorMonto()).toBeNull();
    expect(prueba.formularioValido()).toBe(false);
    prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: 'Devuelto desde el panel' });
    expect(prueba.formularioValido()).toBe(true);
  });

  it('muestra dónde se devuelve', () => {
    expect(fixture.nativeElement.textContent).toContain('desde el panel de mercado pago (pago 999)');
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

  it('rechaza un motivo corto y no manda nada', () => {
    prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: 'ok' });
    expect(prueba.errorMotivo()).toBe(true);
    expect(prueba.formularioValido()).toBe(false);
    prueba.confirmar();
    expect(http.match(`${URL}/p1/devolucion`)).toEqual([]);
  });

  it('confirmar manda el PUT con el motivo sin espacios y emite registrada', () => {
    prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: '  Devuelto desde el panel  ' });
    prueba.confirmar();

    const req = http.expectOne(`${URL}/p1/devolucion`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ fecha: hoyIso(), monto: 1500, motivo: 'Devuelto desde el panel' });
    const respuesta = pago({ estado: 'DEVUELTO' });
    req.flush(respuesta);
    expect(registrada).toHaveBeenCalledWith(respuesta);
    expect(fallida).not.toHaveBeenCalled();
  });

  it('un error avisa con mensaje-dialog y emite fallida', () => {
    prueba.datos.set({ fecha: hoyIso(), monto: 1500, motivo: 'Devuelto desde el panel' });
    prueba.confirmar();
    http.expectOne(`${URL}/p1/devolucion`).flush(
      { message: 'La entidad ya existe: Este pago ya figura como devuelto' },
      { status: 409, statusText: 'Conflict' },
    );
    expect(avisar).toHaveBeenCalledWith('error', 'No se pudo registrar la devolución', expect.stringContaining('ya figura como devuelto'));
    expect(fallida).toHaveBeenCalled();
    expect(registrada).not.toHaveBeenCalled();
  });

  it('cancelar emite cancelada', () => {
    prueba.descartar();
    expect(cancelada).toHaveBeenCalled();
  });
});
