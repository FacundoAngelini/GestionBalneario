import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../core/environments/environment';
import { PerfilUsuario, SolicitudCambioDni } from '../../data-access/usuario-model';
import { Perfil } from './perfil';

const PERFIL = `${environment.apiUrl}/usuarios/me`;
const CAMBIO_DNI = `${environment.apiUrl}/clientes/me/solicitudes/cambio-dni`;

const perfilCliente: PerfilUsuario = {
  nombreUsuario: 'mgomez',
  roles: ['ROLE_CLIENTE'],
  tipoPerfil: 'CLIENTE',
  cliente: {
    publicId: 'c1', nombre: 'María', apellido: 'Gómez', dni: 30111222, email: 'm@example.com',
    telefono: '5491100000000', fechaAlta: '2026-01-10', estado: true,
  },
  empleado: null,
};

const solicitud = (cambios: Partial<SolicitudCambioDni> = {}): SolicitudCambioDni => ({
  publicId: 's1', estado: 'PENDIENTE', dniSolicitado: 30999888, fechaSolicitud: '2026-12-10T10:00:00',
  fechaResolucion: null, motivoRechazo: null, ...cambios,
});

describe('Perfil', () => {
  let fixture: ComponentFixture<Perfil>;
  let http: HttpTestingController;

  const texto = () => fixture.nativeElement.textContent as string;
  const cargar = async (perfil: PerfilUsuario, cambio: SolicitudCambioDni | null | 'ninguno') => {
    // whenStable esperaría los pedidos pendientes: se responden a mano, en orden
    const pausa = async () => {
      await new Promise((r) => setTimeout(r));
      fixture.detectChanges();
    };
    fixture.detectChanges();
    await pausa();
    http.expectOne(PERFIL).flush(perfil);
    await pausa();
    if (cambio !== 'ninguno') http.expectOne(CAMBIO_DNI).flush(cambio);
    await pausa();
    await fixture.whenStable();
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Perfil],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    fixture = TestBed.createComponent(Perfil);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('un cliente sin solicitudes ve el botón para pedir el cambio de DNI', async () => {
    await cargar(perfilCliente, null);
    expect(texto()).toContain('Solicitar cambio de DNI');
  });

  it('con un cambio pendiente lo avisa y no ofrece pedir otro', async () => {
    await cargar(perfilCliente, solicitud());
    expect(texto()).toContain('Pediste cambiar tu DNI a 30999888');
    expect(texto()).not.toContain('Solicitar cambio de DNI');
  });

  it('con el último rechazado muestra el motivo y deja pedir otro', async () => {
    await cargar(perfilCliente, solicitud({ estado: 'RECHAZADA', motivoRechazo: 'La foto no se lee' }));
    expect(texto()).toContain('Motivo: La foto no se lee');
    expect(texto()).toContain('Solicitar cambio de DNI');
  });

  it('una cuenta sin ficha de cliente no consulta el cambio de DNI', async () => {
    await cargar({ ...perfilCliente, tipoPerfil: 'ADMINISTRADOR', roles: ['ROLE_ADMIN'], cliente: null }, 'ninguno');
    http.expectNone(CAMBIO_DNI);
    expect(texto()).not.toContain('Solicitar cambio de DNI');
  });
});
