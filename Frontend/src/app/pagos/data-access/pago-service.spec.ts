import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { FILTROS_VACIOS } from './pago-model';
import { PagoService } from './pago-service';

const URL = `${environment.apiUrl}/pagos`;

describe('PagoService', () => {
  let servicio: PagoService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(PagoService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sin filtros manda solo la página y el tamaño', () => {
    servicio.listar(FILTROS_VACIOS, 0).subscribe();
    const req = http.expectOne((r) => r.url === URL);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.keys().sort()).toEqual(['pagina', 'tamanio']);
    expect(req.request.params.get('pagina')).toBe('0');
    expect(req.request.params.get('tamanio')).toBe('20');
    req.flush({ contenido: [], pagina: 0, tamanio: 20, totalElementos: 0, totalPaginas: 0 });
  });

  it('manda cada filtro completo con el nombre del backend', () => {
    servicio
      .listar({ fechaDesde: '2026-12-01', fechaHasta: '2026-12-08', tipo: 'RESERVA', metodo: 'EFECTIVO', estado: 'A_DEVOLVER' }, 2)
      .subscribe();
    const req = http.expectOne((r) => r.url === URL);
    expect(req.request.params.get('fechaDesde')).toBe('2026-12-01');
    expect(req.request.params.get('fechaHasta')).toBe('2026-12-08');
    expect(req.request.params.get('tipo')).toBe('RESERVA');
    expect(req.request.params.get('metodo')).toBe('EFECTIVO');
    expect(req.request.params.get('estado')).toBe('A_DEVOLVER');
    expect(req.request.params.get('pagina')).toBe('2');
    req.flush({ contenido: [], pagina: 2, tamanio: 20, totalElementos: 0, totalPaginas: 0 });
  });

  it('pide el detalle de un pago', () => {
    servicio.detalle('p1').subscribe();
    const req = http.expectOne(`${URL}/p1/detalle`);
    expect(req.request.method).toBe('GET');
    req.flush({});
  });
});
