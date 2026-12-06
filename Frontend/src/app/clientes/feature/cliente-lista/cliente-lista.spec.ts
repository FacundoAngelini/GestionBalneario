import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ClientesLista } from './cliente-lista';

describe('ClientesLista', () => {
  let component: ClientesLista;
  let fixture: ComponentFixture<ClientesLista>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ClientesLista],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(ClientesLista);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
