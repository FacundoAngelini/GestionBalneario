import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CargarProducto } from './cargar-producto';

describe('CargarProducto', () => {
  let component: CargarProducto;
  let fixture: ComponentFixture<CargarProducto>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CargarProducto],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(CargarProducto);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('muestra el formulario con la casilla de disponibilidad', () => {
    const raiz = fixture.nativeElement as HTMLElement;
    expect(raiz.querySelector('app-producto-form form')).not.toBeNull();
    expect(raiz.querySelector('input[type="checkbox"]')).not.toBeNull();
  });
});
