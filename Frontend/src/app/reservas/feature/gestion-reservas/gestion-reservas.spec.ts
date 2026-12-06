import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { GestionReservas } from './gestion-reservas';

describe('GestionReservas', () => {
  let component: GestionReservas;
  let fixture: ComponentFixture<GestionReservas>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [GestionReservas],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(GestionReservas);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
