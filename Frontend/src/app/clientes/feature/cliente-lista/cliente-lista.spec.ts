import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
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

  it('si falla la búsqueda ofrece reintentar, que la repite', async () => {
    const http = TestBed.inject(HttpTestingController);
    const raiz = fixture.nativeElement as HTMLElement;
    const pedido = () => vi.waitFor(() => http.expectOne((r) => r.url.endsWith('/clientes/gestion')));
    (await pedido()).flush(null, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    const boton = Array.from(raiz.querySelectorAll('button')).find((b) => b.textContent?.includes('Reintentar'))!;
    boton.click();
    fixture.detectChanges();
    expect(raiz.querySelector('[role="alert"]')).toBeNull();
    expect(raiz.textContent).toContain('Buscando…');

    (await pedido()).flush([]);
    fixture.detectChanges();
    expect(raiz.textContent).toContain('No hay clientes que coincidan');
  });
});
