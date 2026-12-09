import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../core/environments/environment';
import { ConfiguracionService } from './configuracion-service';

describe('ConfiguracionService', () => {
  let servicio: ConfiguracionService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(ConfiguracionService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('pide la temporada', () => {
    servicio.obtenerTemporada().subscribe();
    const req = http.expectOne(`${environment.apiUrl}/temporada`);
    expect(req.request.method).toBe('GET');
    req.flush({ inicioTemporada: '2027-12-01', finTemporada: '2028-03-31' });
  });

  it('guarda la temporada con los nombres del backend', () => {
    servicio.guardarTemporada({ inicioTemporada: '2027-12-01', finTemporada: '2028-03-31' }).subscribe();
    const req = http.expectOne(`${environment.apiUrl}/temporada`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ inicioTemporada: '2027-12-01', finTemporada: '2028-03-31' });
    req.flush(req.request.body);
  });

  it('pide la configuración de pagos', () => {
    servicio.obtenerPagos().subscribe();
    const req = http.expectOne(`${environment.apiUrl}/configuracion/pagos`);
    expect(req.request.method).toBe('GET');
    req.flush({ descuentoEfectivo: 10 });
  });

  it('guarda el descuento por efectivo', () => {
    servicio.guardarDescuentoEfectivo(15).subscribe();
    const req = http.expectOne(`${environment.apiUrl}/configuracion/pagos`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ descuentoEfectivo: 15 });
    req.flush({ descuentoEfectivo: 15 });
  });
});
