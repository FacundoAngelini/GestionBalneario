import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Dialogos } from '../../shared/mensaje-dialog/dialogos';
import { CobroPedidoService } from './cobro-pedido-service';
import { CobroPosnet } from './cobro-posnet';
import { ErroresPedido } from './errores-pedido';
import { Pedido } from './pedido-model';

const PEDIDO = { publicId: 'p1', ubicacion: 'Carpa 12', total: 4000 } as Pedido;
const TICKET = { ticketPublicId: 't1' };

describe('CobroPosnet', () => {
  const cobrarPosnet = vi.fn();
  const confirmar = vi.fn();
  const mostrar = vi.fn();

  beforeEach(() => {
    cobrarPosnet.mockReset().mockReturnValue(of(TICKET));
    confirmar.mockReset().mockResolvedValue(true);
    mostrar.mockReset().mockResolvedValue(undefined);
    TestBed.configureTestingModule({
      providers: [
        { provide: CobroPedidoService, useValue: { cobrarPosnet } },
        { provide: Dialogos, useValue: { confirmar } },
        { provide: ErroresPedido, useValue: { mostrar } },
      ],
    });
  });

  it('confirma el total sin descuento y devuelve el ticket', async () => {
    expect(await TestBed.inject(CobroPosnet).cobrar(PEDIDO)).toBe(TICKET);
    expect(confirmar.mock.calls[0][1]).toContain('4.000');
    expect(confirmar.mock.calls[0][1]).toContain('sin descuento');
    expect(cobrarPosnet).toHaveBeenCalledWith('p1');
  });

  it('no cobra si no se confirma', async () => {
    confirmar.mockResolvedValue(false);
    expect(await TestBed.inject(CobroPosnet).cobrar(PEDIDO)).toBeNull();
    expect(cobrarPosnet).not.toHaveBeenCalled();
  });

  it('si falla avisa y devuelve null', async () => {
    cobrarPosnet.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 409 })));
    expect(await TestBed.inject(CobroPosnet).cobrar(PEDIDO)).toBeNull();
    expect(mostrar).toHaveBeenCalledWith(expect.any(HttpErrorResponse), 'cobrar');
  });
});
