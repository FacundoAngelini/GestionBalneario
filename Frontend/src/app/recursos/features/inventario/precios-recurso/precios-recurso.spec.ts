import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PreciosRecurso } from './precios-recurso';

describe('PreciosRecurso', () => {
  let component: PreciosRecurso;
  let fixture: ComponentFixture<PreciosRecurso>;

  beforeEach(async () => {
    // El entorno de pruebas no trae matchMedia y el componente lo usa para saber si es celular
    vi.stubGlobal('matchMedia', (query: string) => ({ matches: false, media: query, addListener() {}, removeListener() {}, addEventListener() {}, removeEventListener() {} }));
    await TestBed.configureTestingModule({
      imports: [PreciosRecurso],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(PreciosRecurso);
    component = fixture.componentInstance;
    // Inputs obligatorios que en la pantalla le pasa el inventario
    fixture.componentRef.setInput('recurso', {
      publicId: 'r-1',
      tipo: 'CARPA',
      nombre: 'Carpa 1',
      esReservable: true,
      sectorPublicId: 's-1',
      numero: 1,
      pasillo: 1,
      capacidad: 4,
      tamanio: null,
    });
    fixture.componentRef.setInput('precios', []);
    await fixture.whenStable();
  });

  afterEach(() => vi.unstubAllGlobals());

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
