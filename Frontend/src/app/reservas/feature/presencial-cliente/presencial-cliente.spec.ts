import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PresencialCliente } from './presencial-cliente';

describe('PresencialCliente', () => {
  let component: PresencialCliente;
  let fixture: ComponentFixture<PresencialCliente>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PresencialCliente],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(PresencialCliente);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
