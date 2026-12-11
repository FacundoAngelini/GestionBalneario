import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { environment } from '../../../core/environments/environment';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { SolicitarCambioDni } from './solicitar-cambio-dni';

const API = `${environment.apiUrl}/clientes/me/solicitudes/cambio-dni`;
const JPG = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 0, 0, 0, 0, 0, 0, 0, 0]);

interface Prueba {
  frente: { set(f: File | null): void };
  dorso: { set(f: File | null): void };
  formulario: {
    (): { invalid(): boolean };
    dni: { (): { value: { set(v: number | null): void }; errors(): { message?: string }[] } };
    comentario: { (): { value: { set(v: string): void } } };
  };
}

describe('SolicitarCambioDni', () => {
  let fixture: ComponentFixture<SolicitarCambioDni>;
  let prueba: Prueba;
  let http: HttpTestingController;
  let avisar: ReturnType<typeof vi.fn>;
  let enviadas: unknown[];

  const foto = (nombre: string) => new File([JPG], nombre, { type: 'image/jpeg' });
  const enviar = () => (fixture.nativeElement.querySelector('button[type=submit]') as HTMLButtonElement);
  const completar = (dni: number) => {
    prueba.formulario.dni().value.set(dni);
    prueba.frente.set(foto('frente.jpg'));
    prueba.dorso.set(foto('dorso.jpg'));
    fixture.detectChanges();
  };
  // El envío es asíncrono: deja correr las promesas pendientes (respuesta, modal y emisión)
  const asentar = async () => {
    for (let i = 0; i < 5; i++) await new Promise((r) => setTimeout(r));
    await fixture.whenStable();
  };
  const mandar = async () => {
    fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit', { cancelable: true }));
    await fixture.whenStable();
  };

  beforeEach(async () => {
    URL.createObjectURL = vi.fn(() => 'blob:x');
    URL.revokeObjectURL = vi.fn();
    avisar = vi.fn().mockResolvedValue(undefined);
    await TestBed.configureTestingModule({
      imports: [SolicitarCambioDni],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: Dialogos, useValue: { avisar } }],
    }).compileComponents();
    fixture = TestBed.createComponent(SolicitarCambioDni);
    fixture.componentRef.setInput('dniActual', 30111222);
    enviadas = [];
    fixture.componentInstance.enviada.subscribe((s) => enviadas.push(s));
    prueba = fixture.componentInstance as unknown as Prueba;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('explica qué hace falta, qué pasa después y qué se hace con las fotos', () => {
    const puntos = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('.aviso-dni dt'));
    expect(puntos.map((p) => p.textContent)).toEqual(['Qué necesitás', 'Qué pasa después', 'Tus fotos']);
  });

  it('sin las dos fotos no se puede enviar', () => {
    prueba.formulario.dni().value.set(30999888);
    prueba.frente.set(foto('frente.jpg'));
    fixture.detectChanges();
    expect(enviar().disabled).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Elegí las dos fotos');
  });

  it.each([
    [999_999, 'El DNI debe tener 7 u 8 dígitos'],
    [100_000_000, 'El DNI debe tener 7 u 8 dígitos'],
    [30111222, 'Ese ya es el DNI de tu cuenta'],
  ])('el DNI %s es inválido: %s', (dni, mensaje) => {
    completar(dni);
    expect(prueba.formulario.dni().errors()[0]?.message).toBe(mensaje);
    expect(enviar().disabled).toBe(true);
  });

  it('manda número, comentario y las dos fotos en un solo FormData', async () => {
    completar(30999888);
    prueba.formulario.comentario().value.set('  Me equivoqué  ');
    fixture.detectChanges();
    expect(enviar().disabled).toBe(false);

    await mandar();
    const req = http.expectOne(API);
    expect(req.request.method).toBe('POST');
    const cuerpo = req.request.body as FormData;
    expect(cuerpo.get('dni')).toBe('30999888');
    expect(cuerpo.get('comentario')).toBe('Me equivoqué');
    expect((cuerpo.get('frente') as File).name).toBe('frente.jpg');
    expect((cuerpo.get('dorso') as File).name).toBe('dorso.jpg');
    // Sin Content-Type fijo: el navegador arma el multipart
    expect(req.request.headers.has('Content-Type')).toBe(false);
    req.flush({ publicId: 's1', estado: 'PENDIENTE', dniSolicitado: 30999888, fechaSolicitud: '2026-12-10T10:00:00', fechaResolucion: null, motivoRechazo: null });
    await asentar();

    expect(avisar).toHaveBeenCalledWith('exito', 'Solicitud enviada', expect.any(String));
    expect(enviadas).toHaveLength(1);
  });

  it('mientras envía, el botón dice "Enviando…" y queda deshabilitado sin perder el foco', async () => {
    completar(30999888);
    await mandar();
    fixture.detectChanges();
    expect(enviar().textContent).toContain('Enviando…');
    expect(enviar().getAttribute('aria-disabled')).toBe('true');
    expect(enviar().disabled).toBe(false); // con el atributo nativo perdería el foco

    http.expectOne((r) => r.url.includes('cambio-dni')).flush(null, { status: 500, statusText: 'Error' });
    await asentar();
    fixture.detectChanges();
    expect(enviar().textContent).toContain('Enviar solicitud');
  });

  it('un DNI de otra cuenta (409) se muestra en el campo', async () => {
    completar(30999888);
    await mandar();
    http.expectOne(API).flush(
      { message: 'Ese DNI ya está registrado en otra cuenta. Comunicate con el balneario' },
      { status: 409, statusText: 'Conflict' },
    );
    await asentar();
    expect(prueba.formulario.dni().errors().at(-1)?.message).toContain('registrado en otra cuenta');
    expect(avisar).not.toHaveBeenCalled();
    expect(enviadas).toHaveLength(0);
  });

  it('una pendiente (409) se avisa en un modal', async () => {
    completar(30999888);
    await mandar();
    http.expectOne(API).flush(
      { message: 'Ya tenés una solicitud de cambio de DNI pendiente. Te vamos a avisar por mail cuando la revisen' },
      { status: 409, statusText: 'Conflict' },
    );
    await asentar();
    expect(avisar).toHaveBeenCalledWith('error', 'No se pudo enviar la solicitud', expect.stringContaining('pendiente'));
  });
});
