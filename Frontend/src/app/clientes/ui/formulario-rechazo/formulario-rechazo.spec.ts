import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { environment } from '../../../core/environments/environment';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { SolicitudCliente } from '../../data-access/solicitud-model';
import { FormularioRechazo } from './formulario-rechazo';

const URL = `${environment.apiUrl}/clientes/solicitudes`;

const SOLICITUD = {
  publicId: 's1', tipo: 'REACTIVACION', estado: 'PENDIENTE', fechaSolicitud: '2026-12-09T10:00:00', comentario: null,
  clientePublicId: 'c1', clienteNombre: 'María', clienteApellido: 'Gómez', dni: 1, email: 'm@x.com',
  nombreUsuario: 'mgomez', clienteActivo: false, fechaResolucion: null, revisor: null, motivoRechazo: null,
} as SolicitudCliente;

describe('FormularioRechazo', () => {
  let fixture: ComponentFixture<FormularioRechazo>;
  let http: HttpTestingController;
  let avisar: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    avisar = vi.fn().mockResolvedValue(undefined);
    await TestBed.configureTestingModule({
      imports: [FormularioRechazo],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: Dialogos, useValue: { avisar } }],
    }).compileComponents();
    fixture = TestBed.createComponent(FormularioRechazo);
    fixture.componentRef.setInput('solicitud', SOLICITUD);
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  const textarea = (): HTMLTextAreaElement => fixture.nativeElement.querySelector('textarea');
  const confirmar = (): HTMLButtonElement =>
    Array.from(fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>)
      .find((b) => b.textContent?.includes('Confirmar rechazo'))!;

  async function escribir(valor: string) {
    textarea().value = valor;
    textarea().dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  it('el botón queda deshabilitado hasta tener entre 5 y 300 caracteres (sin contar espacios de los extremos)', async () => {
    expect(confirmar().disabled).toBe(true);
    await escribir('   abcd   ');
    expect(confirmar().disabled).toBe(true);
    await escribir('abcde');
    expect(confirmar().disabled).toBe(false);
    await escribir('a'.repeat(301));
    expect(confirmar().disabled).toBe(true);
  });

  it('manda el motivo sin espacios de los extremos y emite rechazada', async () => {
    const rechazada = vi.fn();
    fixture.componentInstance.rechazada.subscribe(rechazada);
    await escribir('  Deuda pendiente  ');
    confirmar().click();

    const req = http.expectOne(`${URL}/s1/rechazar`);
    expect(req.request.body).toEqual({ motivo: 'Deuda pendiente' });
    req.flush({ ...SOLICITUD, estado: 'RECHAZADA' });
    expect(rechazada).toHaveBeenCalled();
  });

  it('un error se muestra en el diálogo y emite fallida', async () => {
    const fallida = vi.fn();
    fixture.componentInstance.fallida.subscribe(fallida);
    await escribir('Deuda pendiente');
    confirmar().click();

    http.expectOne(`${URL}/s1/rechazar`).flush({ message: 'La solicitud ya fue resuelta. Actualizá el listado' },
      { status: 409, statusText: 'Conflict' });
    expect(avisar).toHaveBeenCalledWith('error', 'No se pudo rechazar la solicitud', 'La solicitud ya fue resuelta. Actualizá el listado');
    expect(fallida).toHaveBeenCalled();
  });
});
