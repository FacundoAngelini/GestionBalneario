import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Detalle } from './detalle';

describe('Detalle', () => {
  let component: Detalle;
  let fixture: ComponentFixture<Detalle>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Detalle],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(Detalle);
    component = fixture.componentInstance;
    fixture.detectChanges();

    // Sin sesión de gestión, busca el producto entre los disponibles
    TestBed.inject(HttpTestingController)
      .expectOne((r) => r.url.endsWith('/productos/disponibles'))
      .flush([{ publicId: '', nombre: 'Café con leche', precio: 1500, categoria: 'DESAYUNO', productoDisponible: true }]);
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('sin permisos de gestión muestra el producto sin botones de edición', () => {
    fixture.detectChanges();
    const raiz = fixture.nativeElement as HTMLElement;
    expect(raiz.textContent).toContain('Café con leche');
    expect(raiz.textContent).not.toContain('Editar producto');
    expect(raiz.querySelector('app-producto-form')).toBeNull();
  });
});

describe('Detalle de un producto que no está entre los disponibles', () => {
  it('muestra el error de carga en lugar de romperse', async () => {
    await TestBed.configureTestingModule({
      imports: [Detalle],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    const fixture = TestBed.createComponent(Detalle);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne((r) => r.url.endsWith('/productos/disponibles'))
      .flush([]);
    await fixture.whenStable();
    fixture.detectChanges();

    const raiz = fixture.nativeElement as HTMLElement;
    expect(raiz.textContent).toContain('No se pudo cargar el producto.');
    expect(raiz.querySelector('button')?.textContent).toContain('Reintentar');
  });
});
