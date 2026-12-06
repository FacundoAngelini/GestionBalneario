import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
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
});
