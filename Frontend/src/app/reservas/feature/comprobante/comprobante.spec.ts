import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { ComprobanteReserva } from './comprobante';

describe('ComprobanteReserva', () => {
  let component: ComprobanteReserva;
  let fixture: ComponentFixture<ComprobanteReserva>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ComprobanteReserva],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(ComprobanteReserva);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  describe('si falla la carga', () => {
    let http: HttpTestingController;
    const raiz = () => fixture.nativeElement as HTMLElement;
    const reintentar = () =>
      Array.from(raiz().querySelectorAll('button')).find((b) => b.textContent?.includes('Reintentar'));
    const responder = (status: number) => {
      http.expectOne((r) => r.url.endsWith('/x1/cobro')).flush(null, { status, statusText: 'Error' });
      fixture.detectChanges();
    };

    beforeEach(() => {
      TestBed.resetTestingModule();
      TestBed.configureTestingModule({
        imports: [ComprobanteReserva],
        providers: [
          provideRouter([]),
          provideHttpClient(),
          provideHttpClientTesting(),
          {
            provide: ActivatedRoute,
            useValue: { snapshot: { paramMap: convertToParamMap({ id: 'x1' }), queryParamMap: convertToParamMap({}) } },
          },
        ],
      });
      fixture = TestBed.createComponent(ComprobanteReserva);
      http = TestBed.inject(HttpTestingController);
      fixture.detectChanges();
    });

    it('un error del servidor ofrece reintentar, que vuelve a pedir los datos', () => {
      responder(500);
      expect(raiz().querySelector('[role="alert"]')).not.toBeNull();

      reintentar()!.click();
      fixture.detectChanges();
      expect(raiz().querySelector('[role="alert"]')).toBeNull();
      expect(raiz().textContent).toContain('Cargando');
      responder(500);
    });

    it('si no existe, no ofrece reintentar', () => {
      responder(404);
      expect(raiz().querySelector('[role="alert"]')).not.toBeNull();
      expect(reintentar()).toBeUndefined();
    });
  });
});
