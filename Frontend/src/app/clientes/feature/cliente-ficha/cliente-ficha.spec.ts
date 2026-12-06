import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ClienteFicha } from './cliente-ficha';

describe('ClienteFicha', () => {
  let component: ClienteFicha;
  let fixture: ComponentFixture<ClienteFicha>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ClienteFicha],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(ClienteFicha);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
