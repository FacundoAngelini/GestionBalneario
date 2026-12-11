import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../core/environments/environment';
import { hoyIso } from '../../../core/utils/fechas';
import { Reserva } from '../../data-access/reserva-model';
import { GestionReservas } from './gestion-reservas';

const URL_RESERVAS = `${environment.apiUrl}/reservas`;

// Acceso a los miembros protegidos que se prueban
interface GestionReservasPrueba {
  descuento: { set(v: number): void };
  datosCobro: { set(v: { metodo: string }): void };
  montoACobrar(r: Reserva): number;
  vencimiento(r: Reserva): { texto: string; urgente: boolean } | null;
  pedirCobro(r: Reserva): void;
  confirmarCobro(r: Reserva): void;
  reservas: { set(v: Reserva[]): void };
  vista: { set(v: string): void };
  revisar(): Reserva[];
  visibles(): Reserva[];
  pedirResolucion(r: Reserva): void;
  datosRevision: { set(v: { motivo: string }): void };
  confirmarResolucion(): void;
  pedirAnulacion(r: Reserva): void;
  datosMotivo: { set(v: { motivo: string }): void };
  devolverDinero: { set(v: boolean): void; (): boolean };
  confirmarAnulacion(): void;
  dondeSeDevolveria(r: Reserva): string;
}

const reserva = (cambios: Partial<Reserva> = {}): Reserva =>
  ({
    publicId: 'r1',
    clientePublicId: 'c1',
    modalidad: 'DIA',
    montoTotal: 20000,
    fechaInicio: hoyIso(),
    fechaFin: hoyIso(),
    recursosPublicIds: [],
    estadoReserva: 'PENDIENTE',
    recursosDetalle: [],
    clienteNombre: 'Cliente',
    clienteDni: 1,
    pagoOnline: false,
    ...cambios,
  }) as Reserva;

describe('GestionReservas', () => {
  let component: GestionReservas;
  let prueba: GestionReservasPrueba;
  let fixture: ComponentFixture<GestionReservas>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [GestionReservas],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(GestionReservas);
    component = fixture.componentInstance;
    prueba = component as unknown as GestionReservasPrueba;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('si fallan las reservas ofrece reintentar junto al error', () => {
    http.expectOne(URL_RESERVAS).flush(null, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    const alerta = (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')!;
    (alerta.querySelector('button') as HTMLButtonElement).click();
    http.expectOne(URL_RESERVAS).flush([]);
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')).toBeNull();
  });

  it('el descuento se aplica solo al cobrar en efectivo', () => {
    prueba.descuento.set(10);
    expect(prueba.montoACobrar(reserva())).toBe(18000);
    prueba.datosCobro.set({ metodo: 'TARJETA' });
    expect(prueba.montoACobrar(reserva())).toBe(20000);
    prueba.datosCobro.set({ metodo: 'MERCADO_PAGO' });
    expect(prueba.montoACobrar(reserva())).toBe(20000);
  });

  it('registra el cobro con el medio elegido', () => {
    const r = reserva();
    prueba.pedirCobro(r);
    prueba.datosCobro.set({ metodo: 'MERCADO_PAGO' });
    prueba.confirmarCobro(r);

    const req = http.expectOne(`${URL_RESERVAS}/r1/cobro`);
    expect(req.request.body).toEqual({ metodoPago: 'MERCADO_PAGO' });
  });

  it('el vencimiento depende de la forma de pago', () => {
    expect(prueba.vencimiento(reserva({ pagoOnline: true }))?.texto).toContain('pago online');
    expect(prueba.vencimiento(reserva())?.texto).toContain('vence hoy');
    expect(prueba.vencimiento(reserva({ fechaInicio: '2000-01-01' }))?.urgente).toBe(true);
    expect(prueba.vencimiento(reserva({ estadoReserva: 'CONFIRMADA' }))).toBeNull();
  });

  it('la pestaña Revisar muestra solo las reservas con un aviso sin resolver', () => {
    prueba.reservas.set([reserva({ publicId: 'a', requiereRevision: true }), reserva({ publicId: 'b' })]);
    prueba.vista.set('REVISAR');
    expect(prueba.revisar().map((r) => r.publicId)).toEqual(['a']);
    expect(prueba.visibles().map((r) => r.publicId)).toEqual(['a']);
  });

  it('marcar como resuelto manda el motivo y actualiza la tarjeta', () => {
    const r = reserva({ requiereRevision: true, estadoReserva: 'CONFIRMADA' });
    prueba.reservas.set([r]);
    http.match(() => true).forEach((req) => req.flush([])); // carga inicial y configuración

    prueba.pedirResolucion(r);
    http.expectOne(`${URL_RESERVAS}/r1/historial`).flush([
      { publicId: 'e1', accion: 'REQUIERE_REVISION', usuario: 'sistema', empleado: null, fecha: '', motivo: null, detalle: 'Devolver el pago' },
    ]);
    prueba.datosRevision.set({ motivo: '  Se devolvió el pago  ' });
    prueba.confirmarResolucion();

    const req = http.expectOne(`${URL_RESERVAS}/r1/revision/resolver`);
    expect(req.request.body).toEqual({ motivo: 'Se devolvió el pago' });
    req.flush({ ...r, requiereRevision: false });
    expect(prueba.revisar()).toEqual([]);
  });

  it('con un motivo corto no se manda nada', () => {
    const r = reserva({ requiereRevision: true });
    prueba.pedirResolucion(r);
    prueba.datosRevision.set({ motivo: 'ok' });
    prueba.confirmarResolucion();
    expect(http.match(`${URL_RESERVAS}/r1/revision/resolver`)).toEqual([]);
  });

  describe('anular cobro (C.6d)', () => {
    const cobrada = (cambios: Partial<Reserva> = {}) =>
      reserva({
        estadoReserva: 'CONFIRMADA',
        cobro: { monto: 18000, descuento: 10, metodoPago: 'EFECTIVO', fecha: null, cobradoPor: 'cajero' },
        ...cambios,
      });

    it('por defecto no pide devolver el dinero', () => {
      const r = cobrada();
      prueba.pedirAnulacion(r);
      expect(prueba.devolverDinero()).toBe(false);
      prueba.datosMotivo.set({ motivo: '  Cobrado por error  ' });
      prueba.confirmarAnulacion();

      const req = http.expectOne(`${URL_RESERVAS}/r1/cobro/anular`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ motivo: 'Cobrado por error', devolverDinero: false });
    });

    it('con el checkbox tildado manda devolverDinero', () => {
      const r = cobrada();
      prueba.pedirAnulacion(r);
      prueba.datosMotivo.set({ motivo: 'El cliente pidió el reembolso' });
      prueba.devolverDinero.set(true);
      prueba.confirmarAnulacion();

      const req = http.expectOne(`${URL_RESERVAS}/r1/cobro/anular`);
      expect(req.request.body).toEqual({ motivo: 'El cliente pidió el reembolso', devolverDinero: true });
    });

    it('al abrir otra anulación el checkbox vuelve a destildarse', () => {
      prueba.pedirAnulacion(cobrada());
      prueba.devolverDinero.set(true);
      prueba.pedirAnulacion(cobrada({ publicId: 'r2' }));
      expect(prueba.devolverDinero()).toBe(false);
    });

    it('la ayuda dice por dónde se devuelve', () => {
      expect(prueba.dondeSeDevolveria(cobrada())).toContain('mismo medio');
      const online = cobrada({
        pagoOnline: true,
        cobro: { monto: 20000, descuento: 0, metodoPago: 'MERCADO_PAGO', fecha: null, cobradoPor: null },
      });
      expect(prueba.dondeSeDevolveria(online)).toContain('panel de Mercado Pago');
    });
  });
});
