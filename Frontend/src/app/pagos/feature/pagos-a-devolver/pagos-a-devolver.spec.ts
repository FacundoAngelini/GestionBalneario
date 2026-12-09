import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { environment } from '../../../core/environments/environment';
import { hoyIso } from '../../../core/utils/fechas';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { PagoADevolver } from '../../data-access/pago-a-devolver-model';
import { PagosADevolver } from './pagos-a-devolver';

const URL = `${environment.apiUrl}/pagos/a-devolver`;

// Acceso a los miembros protegidos que se prueban (el formulario se prueba en formulario-devolucion.spec.ts)
interface Prueba {
  origen: { set(v: string): void };
  visibles(): PagoADevolver[];
  verEstado(e: string): void;
  pedirDevolucion(p: PagoADevolver): void;
  registrandoId(): string | null;
  origenTexto(p: PagoADevolver): string;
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

  describe('formulario de devolución (componente compartido)', () => {
    const p = pago();

    beforeEach(async () => {
      pedidoDeLista().flush([p]);
      prueba.pedirDevolucion(p);
      fixture.detectChanges();
      await fixture.whenStable();
    });

    /** Completa el formulario desde la pantalla, como lo haría el usuario. */
    const completarYConfirmar = (motivo: string): void => {
      const el = fixture.nativeElement as HTMLElement;
      const textarea = el.querySelector<HTMLTextAreaElement>('textarea')!;
      textarea.value = motivo;
      textarea.dispatchEvent(new Event('input'));
      fixture.detectChanges();
      const confirmar = Array.from(el.querySelectorAll<HTMLButtonElement>('button')).find((b) =>
        b.textContent?.includes('Confirmar devolución'),
      )!;
      confirmar.click();
    };

    it('se abre dentro de la tarjeta del pago', () => {
      expect(prueba.registrandoId()).toBe('p1');
      expect(fixture.nativeElement.querySelector('app-formulario-devolucion')).not.toBeNull();
    });

    it('al registrarla quita la tarjeta', () => {
      completarYConfirmar('Devuelto desde el panel');
      const req = http.expectOne(`${URL}/p1/devolucion`);
      expect(req.request.method).toBe('PUT');
      req.flush(pago({ estado: 'DEVUELTO' }));
      expect(prueba.registrandoId()).toBeNull();
      expect(prueba.visibles()).toEqual([]);
    });

    it('si otra persona ya la registró (409) avisa y recarga la lista', () => {
      completarYConfirmar('Devuelto desde el panel');
      http.expectOne(`${URL}/p1/devolucion`).flush(
        { message: 'La entidad ya existe: Este pago ya figura como devuelto' },
        { status: 409, statusText: 'Conflict' },
      );
      expect(avisar).toHaveBeenCalledWith('error', 'No se pudo registrar la devolución', expect.stringContaining('ya figura como devuelto'));
      expect(prueba.registrandoId()).toBeNull();
      pedidoDeLista().flush([]);
      expect(prueba.visibles()).toEqual([]);
    });
  });
});
