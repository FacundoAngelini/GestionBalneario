import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { environment } from '../../../core/environments/environment';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { Reserva } from '../../data-access/reserva-model';
import { FormularioCancelacion } from './formulario-cancelacion';

const URL = `${environment.apiUrl}/reservas/r1/solicitud-cancelacion`;

const reserva = (publicId: string, nombre: string, monto: number) =>
  ({ publicId, recursosDetalle: [{ publicId: 'x', nombre, tipo: null }], cobro: { monto } }) as unknown as Reserva;

describe('FormularioCancelacion', () => {
  let fixture: ComponentFixture<FormularioCancelacion>;
  let http: HttpTestingController;
  let avisar: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    avisar = vi.fn().mockResolvedValue(undefined);
    await TestBed.configureTestingModule({
      imports: [FormularioCancelacion],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: Dialogos, useValue: { avisar } }],
    }).compileComponents();
    fixture = TestBed.createComponent(FormularioCancelacion);
    fixture.componentRef.setInput('reserva', reserva('r1', 'Carpa 12', 15000));
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  const texto = (): string => fixture.nativeElement.textContent.replace(/\s+/g, ' ');
  const enviar = (): HTMLButtonElement => fixture.nativeElement.querySelector('.btn--primary');

  async function escribir(valor: string) {
    const area: HTMLTextAreaElement = fixture.nativeElement.querySelector('textarea');
    area.value = valor;
    area.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  it('sin comentario se puede enviar', () => {
    const enviada = vi.fn();
    fixture.componentInstance.enviada.subscribe(enviada);
    expect(texto()).toContain('15.000');
    expect(texto()).not.toContain('cochera');
    enviar().click();

    const req = http.expectOne(URL);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ comentario: null, cancelarCocherasAsociadas: false });
    req.flush({ estado: 'PENDIENTE', fechaSolicitud: '2026-12-11T10:00:00', motivoRechazo: null });
    expect(enviada).toHaveBeenCalled();
  });

  it('avisa la cochera que se cancela también y suma lo que se pagó por ella', async () => {
    fixture.componentRef.setInput('cocheras', [reserva('r2', 'Cochera 3', 5000)]);
    await fixture.whenStable();
    expect(texto()).toContain('También se cancela la cochera asociada (Cochera 3)');
    expect(texto()).toContain('20.000');

    await escribir('  Cambio de planes  ');
    enviar().click();
    const req = http.expectOne(URL);
    expect(req.request.body).toEqual({ comentario: 'Cambio de planes', cancelarCocherasAsociadas: true });
    req.flush({});
  });

  it('con más de 300 caracteres no se puede enviar', async () => {
    await escribir('a'.repeat(301));
    expect(enviar().disabled).toBe(true);
  });

  it('un error se muestra y emite fallida', () => {
    const fallida = vi.fn();
    fixture.componentInstance.fallida.subscribe(fallida);
    enviar().click();
    http.expectOne(URL).flush({ message: 'Ya pediste la cancelación de esta reserva' }, { status: 409, statusText: 'Conflict' });
    expect(avisar).toHaveBeenCalledWith('error', 'No se pudo enviar la solicitud', 'Ya pediste la cancelación de esta reserva');
    expect(fallida).toHaveBeenCalled();
  });
});
