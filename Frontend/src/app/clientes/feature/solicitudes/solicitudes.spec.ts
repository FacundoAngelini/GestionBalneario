import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../core/environments/environment';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { SolicitudCliente } from '../../data-access/solicitud-model';
import { Solicitudes } from './solicitudes';

const URL = `${environment.apiUrl}/clientes/solicitudes`;

interface Prueba {
  verEstado(e: string): void;
  aprobar(s: SolicitudCliente): Promise<void>;
  rechazandoId: { set(v: string | null): void; (): string | null };
  solicitudes(): SolicitudCliente[] | null;
}

const solicitud = (cambios: Partial<SolicitudCliente> = {}): SolicitudCliente => ({
  publicId: 's1',
  tipo: 'REACTIVACION',
  estado: 'PENDIENTE',
  fechaSolicitud: '2026-12-09T10:00:00',
  comentario: 'Quiero volver',
  clientePublicId: 'c1',
  clienteNombre: 'María',
  clienteApellido: 'Gómez',
  dni: 30111222,
  email: 'mgomez@example.com',
  nombreUsuario: 'mgomez',
  clienteActivo: false,
  fechaResolucion: null,
  revisor: null,
  motivoRechazo: null,
  ...cambios,
});

describe('Solicitudes', () => {
  let fixture: ComponentFixture<Solicitudes>;
  let prueba: Prueba;
  let http: HttpTestingController;
  let confirmar: ReturnType<typeof vi.fn>;
  let avisar: ReturnType<typeof vi.fn>;

  const pedidoDeLista = (): TestRequest => http.expectOne((r) => r.url === URL && r.method === 'GET');
  const texto = (): string => fixture.nativeElement.textContent as string;

  beforeEach(async () => {
    confirmar = vi.fn().mockResolvedValue(true);
    avisar = vi.fn().mockResolvedValue(undefined);
    await TestBed.configureTestingModule({
      imports: [Solicitudes],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: Dialogos, useValue: { confirmar, avisar } }],
    }).compileComponents();

    fixture = TestBed.createComponent(Solicitudes);
    prueba = fixture.componentInstance as unknown as Prueba;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http?.verify());

  it('al abrir carga las pendientes con sus datos y acciones', async () => {
    const req = pedidoDeLista();
    expect(req.request.params.get('estado')).toBe('PENDIENTE');
    req.flush([solicitud()]);
    await fixture.whenStable();

    expect(texto()).toContain('Reactivación de cuenta · María Gómez');
    expect(texto()).toContain('mgomez');
    expect(texto()).toContain('Quiero volver');
    expect(texto()).toContain('Dada de baja');
    expect(texto()).toContain('Aprobar');
    expect(texto()).toContain('Rechazar');
  });

  it('con un solo tipo no muestra el filtro por tipo', async () => {
    pedidoDeLista().flush([solicitud()]);
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('[aria-label="Tipo de solicitud"]')).toBeNull();
  });

  it('sin pendientes lo avisa', async () => {
    pedidoDeLista().flush([]);
    await fixture.whenStable();
    expect(texto()).toContain('No hay solicitudes pendientes.');
  });

  it('Rechazadas pide su estado y muestra quién resolvió y el motivo, sin acciones', async () => {
    pedidoDeLista().flush([]);
    prueba.verEstado('RECHAZADA');
    const req = pedidoDeLista();
    expect(req.request.params.get('estado')).toBe('RECHAZADA');
    req.flush([solicitud({ estado: 'RECHAZADA', revisor: 'Ana Pérez', fechaResolucion: '2026-12-09T12:00:00', motivoRechazo: 'Deuda pendiente' })]);
    await fixture.whenStable();

    expect(texto()).toContain('Ana Pérez');
    expect(texto()).toContain('Deuda pendiente');
    expect(texto()).not.toContain('Aprobar');
  });

  it('aprobar pide confirmación, llama al backend y quita la tarjeta', async () => {
    pedidoDeLista().flush([solicitud()]);
    await prueba.aprobar(solicitud());

    expect(confirmar).toHaveBeenCalled();
    const req = http.expectOne(`${URL}/s1/aprobar`);
    expect(req.request.method).toBe('PUT');
    req.flush(solicitud({ estado: 'APROBADA' }));
    expect(prueba.solicitudes()).toEqual([]);
  });

  it('si no se confirma, no aprueba', async () => {
    confirmar.mockResolvedValue(false);
    pedidoDeLista().flush([solicitud()]);
    await prueba.aprobar(solicitud());
    http.expectNone(`${URL}/s1/aprobar`);
  });

  it('si otra persona ya la resolvió (409) avisa y recarga', async () => {
    pedidoDeLista().flush([solicitud()]);
    await prueba.aprobar(solicitud());
    http.expectOne(`${URL}/s1/aprobar`).flush(
      { message: 'La solicitud ya fue resuelta. Actualizá el listado' },
      { status: 409, statusText: 'Conflict' },
    );

    expect(avisar).toHaveBeenCalledWith('error', 'No se pudo aprobar la solicitud', 'La solicitud ya fue resuelta. Actualizá el listado');
    pedidoDeLista().flush([]);
  });

  it('Rechazar abre el formulario dentro de la tarjeta', async () => {
    pedidoDeLista().flush([solicitud()]);
    prueba.rechazandoId.set('s1');
    await fixture.whenStable();
    expect(texto()).toContain('El cliente lo recibe por mail.');
  });
});
