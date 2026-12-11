import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { ErroresPedido } from '../../data-access/errores-pedido';
import { EstadoCocina, Pedido } from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { Cocina } from './cocina';

const linea = (nombre: string, estadoCocina: EstadoCocina, hora: string) => ({
  publicId: nombre,
  cantidad: 1,
  precio: 1000,
  producto: { nombre },
  estadoCocina,
  fechaCreacion: `2026-01-10T${hora}:00`,
});

/** Mesa con la comida entregada, una bebida lista y un postre recién pedido. */
const MESA = {
  publicId: 'm5',
  ubicacion: 'Mesa 5',
  fechaCreacion: '2026-01-10T13:00:00',
  detalles: [
    linea('Milanesa', 'ENTREGADO', '13:00'),
    linea('Agua', 'LISTO', '13:30'),
    linea('Flan', 'PENDIENTE', '14:20'),
  ],
} as unknown as Pedido;
const CARPA = {
  publicId: 'c1',
  ubicacion: 'Carpa 12',
  fechaCreacion: '2026-01-10T14:00:00',
  detalles: [linea('Papas', 'PREPARANDO', '14:00')],
} as unknown as Pedido;

describe('Cocina', () => {
  let marcarPreparando: ReturnType<typeof vi.fn>;
  let marcarListo: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    marcarPreparando = vi.fn().mockReturnValue(of({}));
    marcarListo = vi.fn().mockReturnValue(of({}));
    TestBed.configureTestingModule({
      providers: [
        {
          provide: PedidoService,
          useValue: { cocina: () => of([MESA, CARPA]), marcarPreparando, marcarListo },
        },
        { provide: ErroresPedido, useValue: { mostrar: vi.fn() } },
        { provide: Dialogos, useValue: { confirmar: vi.fn().mockResolvedValue(true) } },
      ],
    });
  });

  const crear = () => {
    const fixture = TestBed.createComponent(Cocina);
    fixture.detectChanges();
    return fixture;
  };
  const elegir = (fixture: ReturnType<typeof crear>, texto: string) => {
    const botones = [...fixture.nativeElement.querySelectorAll('.filtro')] as HTMLButtonElement[];
    botones.find((b) => b.textContent?.includes(texto))!.click();
    fixture.detectChanges();
  };
  const productos = (fixture: ReturnType<typeof crear>) =>
    [...fixture.nativeElement.querySelectorAll('.productos li span')].map((e) => (e as HTMLElement).textContent);

  it('marca preparando y listo', async () => {
    const cocina = crear().componentInstance as any;
    await cocina.preparando({ publicId: 'p1' });
    await cocina.listo({ publicId: 'p1', ubicacion: 'Mesa 3' });
    expect(marcarPreparando).toHaveBeenCalledWith('p1');
    expect(marcarListo).toHaveBeenCalledWith('p1');
  });

  it('mientras guarda, la tarjeta dice "Procesando…" y los botones quedan deshabilitados', () => {
    const fixture = crear();
    (fixture.componentInstance as any).procesando.set(MESA.publicId);
    fixture.detectChanges();
    const tarjeta = fixture.nativeElement.querySelector('.pedido[aria-busy="true"]') as HTMLElement;
    expect(tarjeta.querySelector('.pedido__estado')!.textContent).toBe('Procesando…');
    expect((tarjeta.querySelector('button') as HTMLButtonElement).disabled).toBe(true);
  });

  it('en Pendientes muestra solo lo que falta preparar, de lo más viejo a lo más nuevo', () => {
    expect(productos(crear())).toEqual(['Papas', 'Flan']);
  });

  it('en Listos no aparece lo que ya se entregó', () => {
    const fixture = crear();
    elegir(fixture, 'Listos');
    expect(productos(fixture)).toEqual(['Agua']);
  });

  it('cada filtro muestra su cantidad', () => {
    const cantidades = [...crear().nativeElement.querySelectorAll('.filtro__cantidad')].map((e) => (e as HTMLElement).textContent);
    expect(cantidades).toEqual(['2', '1']);
  });
});
