import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { EmpleadosLista } from './empleados-lista';

describe('EmpleadosLista', () => {
  let component: EmpleadosLista;
  let fixture: ComponentFixture<EmpleadosLista>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [EmpleadosLista],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(EmpleadosLista);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
