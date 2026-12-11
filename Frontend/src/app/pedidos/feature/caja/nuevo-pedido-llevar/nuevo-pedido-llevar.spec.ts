import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ProductoService } from '../../../../productos/data-access/producto-service';
import { RecursoService } from '../../../../recursos/data-access/recurso-service';
import { Dialogos } from '../../../../shared/mensaje-dialog/dialogos';
import { ErroresPedido } from '../../../data-access/errores-pedido';
import { PedidoService } from '../../../data-access/pedido-service';
import { NuevoPedidoLlevar } from './nuevo-pedido-llevar';

describe('NuevoPedidoLlevar', () => {
  let crearPresencial: ReturnType<typeof vi.fn>;
  let confirmar: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    crearPresencial = vi.fn().mockReturnValue(of({ pedido: {}, ticket: null }));
    confirmar = vi.fn().mockResolvedValue(true);
    TestBed.configureTestingModule({
      providers: [
        { provide: PedidoService, useValue: { crearPresencial } },
        { provide: RecursoService, useValue: { inventario: () => of([]) } },
        { provide: ProductoService, useValue: { listar: () => of([]) } },
        { provide: ErroresPedido, useValue: { mostrar: vi.fn() } },
        { provide: Dialogos, useValue: { confirmar } },
      ],
    });
  });

  const preparar = () => {
    const c = TestBed.createComponent(NuevoPedidoLlevar).componentInstance as any;
    c.recursoId.set('r1');
    c.seleccion.set([{ producto: { publicId: 'prod1', precio: 100 }, cantidad: 2 }]);
    return c;
  };

  it('al entregar: envía pagaAlEntregar y no metodoPago', async () => {
    const c = preparar();
    c.forma.set('AL_ENTREGAR');
    await c.crear();
    const request = crearPresencial.mock.calls[0][0];
    expect(request.pagaAlEntregar).toBe(true);
    expect('metodoPago' in request).toBe(false);
  });

  it('paga ahora: envía el medio de pago y ningún importe', async () => {
    const c = preparar();
    c.forma.set('MERCADO_PAGO');
    await c.crear();
    const request = crearPresencial.mock.calls[0][0];
    expect(request.metodoPago).toBe('MERCADO_PAGO');
    expect(request.pagaAlEntregar).toBeUndefined();
    expect(JSON.stringify(request)).not.toMatch(/total|precio|descuento/i);
  });

  it('busca por número o pasillo, con pocos resultados y el número exacto primero', () => {
    const c = preparar();
    c.recursos.set(
      Array.from({ length: 30 }, (_, i) => ({ publicId: `c${i + 1}`, tipo: 'CARPA', numero: i + 1, pasillo: (i % 3) + 1 })),
    );
    const numeros = () => c.resultados().map((r: { numero: number }) => r.numero);
    expect(numeros()).toEqual([]);
    c.busqueda.set('2');
    expect(numeros()).toEqual([2, 20, 21, 22, 23, 24, 25, 26]);
    expect(c.masResultados()).toBe(3);
    c.busqueda.set('pasillo 3');
    expect(numeros()).toEqual([3, 6, 9, 12, 15, 18, 21, 24]);
    c.busqueda.set('2');
    c.elegirUnico(new Event('keydown'));
    expect(c.recursoId()).toBe('c2');
  });

  it('no crea sin lugar, sin productos o si se rechaza la confirmación', async () => {
    const c = preparar();
    confirmar.mockResolvedValue(false);
    await c.crear();
    expect(crearPresencial).not.toHaveBeenCalled();
    confirmar.mockResolvedValue(true);
    c.seleccion.set([]);
    await c.crear();
    expect(crearPresencial).not.toHaveBeenCalled();
  });
});
