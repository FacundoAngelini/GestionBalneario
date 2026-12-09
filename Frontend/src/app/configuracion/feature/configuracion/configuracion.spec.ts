import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../core/environments/environment';
import { formatoFecha } from '../../../core/utils/fechas';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { Configuracion } from './configuracion';

const URL_TEMPORADA = `${environment.apiUrl}/temporada`;
const URL_PAGOS = `${environment.apiUrl}/configuracion/pagos`;
const TEMPORADA = { inicioTemporada: '2027-12-01', finTemporada: '2028-03-31' };

// Acceso a los miembros protegidos que se prueban
interface Prueba {
  elegirInicio(f: Date | null): void;
  elegirFin(f: Date | null): void;
  errorFin(): string | null;
  puedeGuardarTemporada(): boolean;
  puedeGuardarDescuento(): boolean;
  errorPorcentaje(): string | null;
  ejemplo(): number | null;
  datosDescuento: { set(v: { porcentaje: number | null }): void };
  guardarTemporada(): Promise<void>;
  guardarDescuento(): Promise<void>;
  descartarTemporada(): void;
}

/** Configuración: temporada y descuento por efectivo, solo ADMIN. Mismas validaciones que el backend. */
describe('Configuracion', () => {
  let fixture: ComponentFixture<Configuracion>;
  let prueba: Prueba;
  let http: HttpTestingController;
  let confirmar: ReturnType<typeof vi.fn>;
  let avisar: ReturnType<typeof vi.fn>;

  const raiz = () => fixture.nativeElement as HTMLElement;
  // Texto de "Vigente" de la temporada, con los espacios normalizados
  const vigenteTemporada = () =>
    (raiz().querySelector('#titulo-temporada ~ .configuracion__vigente')?.textContent ?? '').replace(/\s+/g, ' ').trim();
  const rango = (inicio: string, fin: string) => `Vigente: ${formatoFecha(inicio)} al ${formatoFecha(fin)}`;

  const cargar = (temporada: object | null = TEMPORADA, descuento = 10) => {
    const reqTemporada = http.expectOne(URL_TEMPORADA);
    if (temporada) reqTemporada.flush(temporada);
    else reqTemporada.flush({ message: 'No hay ninguna configuración de temporada' }, { status: 400, statusText: 'Bad Request' });
    http.expectOne(URL_PAGOS).flush({ descuentoEfectivo: descuento });
    fixture.detectChanges();
  };

  beforeEach(async () => {
    confirmar = vi.fn().mockResolvedValue(true);
    avisar = vi.fn().mockResolvedValue(undefined);
    // El entorno de pruebas no trae matchMedia y el componente lo usa para saber si es celular
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: false, media: query, addListener() {}, removeListener() {}, addEventListener() {}, removeEventListener() {} }));
    await TestBed.configureTestingModule({
      imports: [Configuracion],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: Dialogos, useValue: { confirmar, avisar } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Configuracion);
    prueba = fixture.componentInstance as unknown as Prueba;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.verify();
    vi.unstubAllGlobals();
  });

  it('muestra la temporada y el descuento vigentes', () => {
    cargar();
    expect(vigenteTemporada()).toBe(rango('2027-12-01', '2028-03-31'));
    expect(raiz().textContent).toContain('Vigente: 10 %');
    expect((raiz().querySelector('#descuento-efectivo') as HTMLInputElement).value).toBe('10');
  });

  it('sin cambios no deja guardar', () => {
    cargar();
    expect(prueba.puedeGuardarTemporada()).toBe(false);
    expect(prueba.puedeGuardarDescuento()).toBe(false);
  });

  it('sin temporada cargada avisa y deja crear la primera', () => {
    cargar(null);
    expect(raiz().textContent).toContain('Todavía no hay una temporada cargada');
    prueba.elegirInicio(new Date(2027, 11, 1));
    prueba.elegirFin(new Date(2028, 2, 31));
    expect(prueba.puedeGuardarTemporada()).toBe(true);
  });

  it('el fin anterior al inicio muestra el error y no deja guardar', () => {
    cargar();
    prueba.elegirFin(new Date(2027, 10, 30));
    fixture.detectChanges();
    expect(prueba.errorFin()).toBe('El fin no puede ser anterior al inicio.');
    expect(raiz().querySelector('#error-fin-temporada')?.textContent).toContain('anterior al inicio');
    expect(prueba.puedeGuardarTemporada()).toBe(false);
  });

  it('inicio y fin el mismo día es válido', () => {
    cargar();
    prueba.elegirFin(new Date(2027, 11, 1));
    expect(prueba.errorFin()).toBeNull();
    expect(prueba.puedeGuardarTemporada()).toBe(true);
  });

  it('guarda la temporada después de confirmar', async () => {
    cargar();
    prueba.elegirFin(new Date(2028, 3, 15));
    const guardado = prueba.guardarTemporada();
    await Promise.resolve();
    const req = http.expectOne((r) => r.method === 'PUT' && r.url === URL_TEMPORADA);
    expect(req.request.body).toEqual({ inicioTemporada: '2027-12-01', finTemporada: '2028-04-15' });
    req.flush({ inicioTemporada: '2027-12-01', finTemporada: '2028-04-15' });
    await guardado;
    fixture.detectChanges();

    expect(confirmar).toHaveBeenCalled();
    expect(avisar).toHaveBeenCalledWith('exito', 'Temporada guardada', expect.any(String));
    expect(vigenteTemporada()).toBe(rango('2027-12-01', '2028-04-15'));
    expect(prueba.puedeGuardarTemporada()).toBe(false);
  });

  it('si no confirma, no manda nada', async () => {
    confirmar.mockResolvedValue(false);
    cargar();
    prueba.elegirFin(new Date(2028, 3, 15));
    await prueba.guardarTemporada();
    http.expectNone((r) => r.method === 'PUT');
  });

  it('con reservas afuera muestra el mensaje del backend (422) y conserva lo elegido', async () => {
    cargar();
    prueba.elegirFin(new Date(2028, 0, 31));
    const guardado = prueba.guardarTemporada();
    await Promise.resolve();
    const mensaje = '3 reservas pendientes o confirmadas quedarían fuera de la temporada. Resolvelas antes de cambiar las fechas.';
    http
      .expectOne((r) => r.method === 'PUT' && r.url === URL_TEMPORADA)
      .flush({ message: mensaje }, { status: 422, statusText: 'Unprocessable Entity' });
    await guardado;

    expect(avisar).toHaveBeenCalledWith('error', 'No se pudo cambiar la temporada', mensaje);
    fixture.detectChanges();
    expect(vigenteTemporada()).toBe(rango('2027-12-01', '2028-03-31'));
    expect(prueba.puedeGuardarTemporada()).toBe(true);
  });

  it('descartar vuelve a la temporada guardada', () => {
    cargar();
    prueba.elegirFin(new Date(2028, 3, 15));
    prueba.descartarTemporada();
    expect(prueba.puedeGuardarTemporada()).toBe(false);
  });

  it.each([
    ['vacío', null, 'El descuento es obligatorio.'],
    ['negativo', -1, 'El descuento debe estar entre 0 y 50 %.'],
    ['mayor a 50', 51, 'El descuento debe estar entre 0 y 50 %.'],
  ])('descuento %s: error y no deja guardar', (_, valor, error) => {
    cargar();
    prueba.datosDescuento.set({ porcentaje: valor });
    fixture.detectChanges();
    expect(prueba.errorPorcentaje()).toBe(error);
    expect(raiz().querySelector('#ayuda-descuento')?.textContent).toContain(error);
    expect(prueba.puedeGuardarDescuento()).toBe(false);
    expect(prueba.ejemplo()).toBeNull();
  });

  it('escribir el porcentaje muestra el ejemplo con el descuento', () => {
    cargar();
    const campo = raiz().querySelector('#descuento-efectivo') as HTMLInputElement;
    campo.value = '15';
    campo.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(prueba.ejemplo()).toBe(8500);
    expect(raiz().querySelector('.configuracion__ejemplo')?.textContent).toContain('8.500');
    expect(prueba.puedeGuardarDescuento()).toBe(true);
  });

  it('guarda el descuento después de confirmar', async () => {
    cargar();
    prueba.datosDescuento.set({ porcentaje: 0 });
    const guardado = prueba.guardarDescuento();
    await Promise.resolve();
    const req = http.expectOne((r) => r.method === 'PUT' && r.url === URL_PAGOS);
    expect(req.request.body).toEqual({ descuentoEfectivo: 0 });
    req.flush({ descuentoEfectivo: 0 });
    await guardado;
    fixture.detectChanges();

    expect(avisar).toHaveBeenCalledWith('exito', 'Descuento guardado', 'El descuento por efectivo es 0 %.');
    expect(raiz().textContent).toContain('Vigente: 0 %');
  });

  it('un error al guardar el descuento se muestra en el diálogo', async () => {
    cargar();
    prueba.datosDescuento.set({ porcentaje: 20 });
    const guardado = prueba.guardarDescuento();
    await Promise.resolve();
    http
      .expectOne((r) => r.method === 'PUT' && r.url === URL_PAGOS)
      .flush({ message: 'Acceso denegado' }, { status: 403, statusText: 'Forbidden' });
    await guardado;
    expect(avisar).toHaveBeenCalledWith('error', 'No se pudo cambiar el descuento', 'Acceso denegado');
  });

  it('si falla la carga del descuento deja reintentar', () => {
    http.expectOne(URL_TEMPORADA).flush(TEMPORADA);
    http.expectOne(URL_PAGOS).flush({}, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    expect(raiz().textContent).toContain('No se pudo cargar el descuento');
    (Array.from(raiz().querySelectorAll('button')).find((b) => b.textContent?.includes('Reintentar')) as HTMLButtonElement).click();
    http.expectOne(URL_PAGOS).flush({ descuentoEfectivo: 5 });
    fixture.detectChanges();
    expect(raiz().textContent).toContain('Vigente: 5 %');
  });
});
