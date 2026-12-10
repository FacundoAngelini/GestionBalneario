import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Dialogos } from '../../shared/mensaje-dialog/dialogos';
import { ErroresPedido, mensajeErrorPedido } from './errores-pedido';

const error = (status: number, message?: string) =>
  new HttpErrorResponse({ status, error: message === undefined ? null : { message } });

describe('mensajeErrorPedido', () => {
  it('sin conexión avisa que no hay servidor', () => {
    expect(mensajeErrorPedido(error(0), 'cargar')).toBe('No se pudo conectar con el servidor');
  });

  it('ante un 401 no devuelve mensaje (lo avisa el interceptor)', () => {
    expect(mensajeErrorPedido(error(401, 'Error de autenticación'), 'cobrar')).toBe('');
  });

  it('un 403 dice que no tiene permiso con ese pedido', () => {
    expect(mensajeErrorPedido(error(403, 'No tiene los permisos suficientes'), 'cancelar')).toBe(
      'No tenés permiso para hacer esto con este pedido.',
    );
  });

  it('un 404 depende de la acción', () => {
    expect(mensajeErrorPedido(error(404, 'La entidad no fue encontrada: x'), 'cuentaMesa')).toBe(
      'La mesa no tiene una cuenta abierta.',
    );
    expect(mensajeErrorPedido(error(404), 'ticket')).toBe('El pedido todavía no tiene ticket.');
  });

  it('usa el mensaje de la regla de negocio sin el prefijo del handler', () => {
    expect(mensajeErrorPedido(error(400, 'Los datos son inválidos: La mesa 4 ya tiene una cuenta abierta'), 'crear')).toBe(
      'La mesa 4 ya tiene una cuenta abierta',
    );
    expect(
      mensajeErrorPedido(error(422, 'No se puede realizar esta acción: El pedido no está pagado'), 'cancelarPagado'),
    ).toBe('El pedido no está pagado');
  });

  it('un 409 al cobrar sin mensaje dice que ya está cobrado', () => {
    expect(mensajeErrorPedido(error(409), 'cobrar')).toBe(
      'El pedido ya está cobrado o tiene un pago en curso en Mercado Pago.',
    );
  });

  it('descarta los mensajes técnicos y los de validación de campos', () => {
    expect(mensajeErrorPedido(error(400, 'could not execute statement; SQL'), 'agregarProducto')).toBe(
      'La cuenta puede estar cerrada o ya cobrada.',
    );
    expect(mensajeErrorPedido(error(400, 'Datos inválidos: pedidos: must not be empty'), 'crear')).toBe(
      'Revisá los productos y el lugar, y volvé a intentar.',
    );
  });

  it('un 5xx da un mensaje genérico', () => {
    expect(mensajeErrorPedido(error(500, 'NullPointerException'), 'cargar')).toBe(
      'Ocurrió un error en el servidor. Intentá de nuevo más tarde.',
    );
  });
});

describe('ErroresPedido', () => {
  let avisar: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    avisar = vi.fn().mockResolvedValue(undefined);
    TestBed.configureTestingModule({ providers: [{ provide: Dialogos, useValue: { avisar } }] });
  });

  it('muestra el error en mensaje-dialog con el título de la acción', async () => {
    await TestBed.inject(ErroresPedido).mostrar(error(403), 'entregar');
    expect(avisar).toHaveBeenCalledWith(
      'error',
      'No se pudo marcar como entregado',
      'No tenés permiso para hacer esto con este pedido.',
    );
  });

  it('ante un 401 no abre ningún diálogo', async () => {
    await TestBed.inject(ErroresPedido).mostrar(error(401), 'cargar');
    expect(avisar).not.toHaveBeenCalled();
  });
});
