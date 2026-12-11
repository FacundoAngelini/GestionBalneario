import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { environment } from '../../../core/environments/environment';
import { SolicitudCliente } from '../../data-access/solicitud-model';
import { DURACION_FOTOS_DNI_MS, FotosDni } from './fotos-dni';

const API = `${environment.apiUrl}/clientes/solicitudes`;

const solicitud: SolicitudCliente = {
  publicId: 's1', tipo: 'CAMBIO_DNI', estado: 'PENDIENTE', fechaSolicitud: '2026-12-09T10:00:00', comentario: null,
  clientePublicId: 'c1', clienteNombre: 'María', clienteApellido: 'Gómez', dni: 30111222, email: 'm@example.com',
  nombreUsuario: 'mgomez', clienteActivo: true, fechaResolucion: null, revisor: null, motivoRechazo: null,
  dniSolicitado: 30999888, tieneFotos: true, reserva: null,
};

interface Prueba {
  ver(): Promise<void>;
  ampliar(lado: 'FRENTE' | 'DORSO'): void;
  urls(): Record<string, string> | null;
  error(): string;
}

describe('FotosDni', () => {
  let fixture: ComponentFixture<FotosDni>;
  let prueba: Prueba;
  let http: HttpTestingController;
  let abrir: ReturnType<typeof vi.fn>;
  let creadas: number;

  const responder = async () => {
    const pedido = prueba.ver();
    await Promise.resolve();
    http.expectOne(`${API}/s1/fotos/FRENTE`).flush(new Blob(['f'], { type: 'image/jpeg' }));
    http.expectOne(`${API}/s1/fotos/DORSO`).flush(new Blob(['d'], { type: 'image/png' }));
    await pedido;
  };

  beforeEach(async () => {
    creadas = 0;
    // jsdom no implementa las URL de objetos
    URL.createObjectURL = vi.fn(() => `blob:foto-${++creadas}`);
    URL.revokeObjectURL = vi.fn();
    abrir = vi.fn();
    await TestBed.configureTestingModule({
      imports: [FotosDni],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: MatDialog, useValue: { open: abrir } }],
    }).compileComponents();
    fixture = TestBed.createComponent(FotosDni);
    fixture.componentRef.setInput('solicitud', solicitud);
    prueba = fixture.componentInstance as unknown as Prueba;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    vi.useRealTimers();
    http.verify();
  });

  it('no pide nada hasta que se tocan "Ver fotos"', () => {
    http.expectNone((r) => r.url.includes('/fotos/'));
    expect(fixture.nativeElement.textContent).toContain('Ver fotos');
  });

  it('pide las dos caras con el JWT y las muestra con URLs locales', async () => {
    await responder();
    fixture.detectChanges();
    expect(prueba.urls()).toEqual({ FRENTE: 'blob:foto-1', DORSO: 'blob:foto-2' });
    const imagenes = fixture.nativeElement.querySelectorAll('img') as NodeListOf<HTMLImageElement>;
    expect(Array.from(imagenes).map((i) => i.getAttribute('src'))).toEqual(['blob:foto-1', 'blob:foto-2']);
  });

  it('al salir de la pantalla revoca las URLs', async () => {
    await responder();
    fixture.destroy();
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:foto-1');
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:foto-2');
  });

  it('a los 5 minutos las descarta solas', async () => {
    vi.useFakeTimers();
    await responder();
    vi.advanceTimersByTime(DURACION_FOTOS_DNI_MS);
    expect(prueba.urls()).toBeNull();
    expect(URL.revokeObjectURL).toHaveBeenCalledTimes(2);
  });

  it('ampliar abre el diálogo con la URL local, sin descargar', async () => {
    await responder();
    prueba.ampliar('DORSO');
    expect(abrir).toHaveBeenCalledTimes(1);
    expect(abrir.mock.calls[0][1].data.url).toBe('blob:foto-2');
  });

  it('si la solicitud ya se resolvió (404) lo avisa', async () => {
    const pedido = prueba.ver();
    await Promise.resolve();
    http.expectOne(`${API}/s1/fotos/FRENTE`).flush(null, { status: 404, statusText: 'Not Found' });
    http.match((r) => r.url === `${API}/s1/fotos/DORSO`).forEach((r) => r.flush(new Blob(['d'])));
    await pedido;
    expect(prueba.error()).toContain('la solicitud se resolvió');
    expect(prueba.urls()).toBeNull();
  });
});
