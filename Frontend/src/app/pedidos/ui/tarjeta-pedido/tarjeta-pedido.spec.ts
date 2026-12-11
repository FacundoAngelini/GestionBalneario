import { TestBed } from '@angular/core/testing';
import { Pedido } from '../../data-access/pedido-model';
import { TarjetaPedido } from './tarjeta-pedido';

const pedido = (extra: Partial<Pedido> = {}): Pedido =>
  ({
    publicId: 'a1b2c3d4-e5f6',
    fechaPedido: '2026-12-10',
    fechaCreacion: '2026-12-10T14:08:00',
    tipoPedido: 'CARPA',
    estadoPedido: 'CONFIRMADO',
    estadoCocina: 'LISTO',
    ubicacion: 'Carpa 12 — Pasillo 3',
    total: 3000,
    detalles: [],
    cuentaCerrada: false,
    pagaAlEntregar: false,
    ...extra,
  }) as Pedido;

const texto = (p: Pedido): string => {
  const fixture = TestBed.createComponent(TarjetaPedido);
  fixture.componentRef.setInput('pedido', p);
  fixture.detectChanges();
  return (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');
};

describe('TarjetaPedido', () => {
  it('muestra el total y lo que se cobró con el descuento', () => {
    const t = texto(pedido({ cobro: { monto: 2700, descuentoPorcentaje: 10, metodoPago: 'EFECTIVO', online: false } }));
    expect(t).toContain('3.000');
    expect(t).toContain('2.700');
    expect(t).toContain('Efectivo, 10 % de descuento');
  });

  it('distingue el posnet del pago online', () => {
    const cobro = { monto: 3000, descuentoPorcentaje: 0, metodoPago: 'MERCADO_PAGO' as const };
    expect(texto(pedido({ cobro: { ...cobro, online: false } }))).toContain('Mercado Pago (posnet)');
    expect(texto(pedido({ cobro: { ...cobro, online: true } }))).toContain('Mercado Pago online');
  });

  it('mientras se procesa lo dice en lugar del estado', () => {
    const fixture = TestBed.createComponent(TarjetaPedido);
    fixture.componentRef.setInput('pedido', pedido());
    fixture.componentRef.setInput('procesando', true);
    fixture.detectChanges();
    const estado = (fixture.nativeElement as HTMLElement).querySelector('.tarjeta__estado')!;
    expect(estado.textContent).toBe('Procesando…');
    expect(estado.getAttribute('role')).toBe('status');
  });

  it('sin cobro no muestra "Cobrado" y dice cómo está la cuenta', () => {
    const t = texto(pedido({ estadoPedido: 'PENDIENTE_PAGO', pagaAlEntregar: true }));
    expect(t).toContain('Paga al entregar');
    expect(t).not.toContain('Cobrado');
    expect(texto(pedido({ estadoPedido: 'PENDIENTE_PAGO', tipoPedido: 'MESA' }))).toContain('Cuenta abierta');
  });
});
