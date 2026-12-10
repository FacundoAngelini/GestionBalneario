import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { of, throwError } from 'rxjs';
import { CobroPedidoService } from '../../data-access/cobro-pedido-service';
import { ErroresPedido } from '../../data-access/errores-pedido';
import { Pedido, TicketPedido } from '../../data-access/pedido-model';
import { CobroEfectivo, totalConDescuento } from './confirmar-cobro-efectivo';

const PEDIDO = { publicId: 'p1', total: 20000, tipoPedido: 'CARPA', ubicacion: 'Carpa 9', detalles: [] } as unknown as Pedido;
const TICKET = { ticketPublicId: 't1', total: 18500 } as TicketPedido;

describe('CobroEfectivo', () => {
  let respuestaDialogo: boolean | undefined;
  let cobrarEfectivo: ReturnType<typeof vi.fn>;
  let mostrar: ReturnType<typeof vi.fn>;
  let open: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    respuestaDialogo = true;
    cobrarEfectivo = vi.fn().mockReturnValue(of(TICKET));
    mostrar = vi.fn().mockResolvedValue(undefined);
    open = vi.fn(() => ({ afterClosed: () => of(respuestaDialogo) }));
    TestBed.configureTestingModule({
      providers: [
        { provide: MatDialog, useValue: { open } },
        { provide: CobroPedidoService, useValue: { cobrarEfectivo } },
        { provide: ErroresPedido, useValue: { mostrar } },
      ],
    });
  });

  it('confirma, cobra y devuelve el ticket', async () => {
    const ticket = await TestBed.inject(CobroEfectivo).cobrar(PEDIDO, 7.5);
    expect(open.mock.calls[0][1].data).toEqual({ pedido: PEDIDO, descuentoPorcentaje: 7.5 });
    expect(cobrarEfectivo).toHaveBeenCalledWith('p1');
    expect(ticket).toBe(TICKET);
  });

  it('si no se confirma no cobra', async () => {
    respuestaDialogo = false;
    expect(await TestBed.inject(CobroEfectivo).cobrar(PEDIDO)).toBeNull();
    expect(cobrarEfectivo).not.toHaveBeenCalled();
  });

  it('si el cobro falla muestra el error y devuelve null', async () => {
    const e = new HttpErrorResponse({ status: 409 });
    cobrarEfectivo.mockReturnValue(throwError(() => e));
    expect(await TestBed.inject(CobroEfectivo).cobrar(PEDIDO)).toBeNull();
    expect(mostrar).toHaveBeenCalledWith(e, 'cobrar');
  });

  it('calcula el total con descuento redondeado a centavos', () => {
    expect(totalConDescuento(20000, 7.5)).toBe(18500);
    expect(totalConDescuento(999.99, 10)).toBe(899.99);
  });
});
