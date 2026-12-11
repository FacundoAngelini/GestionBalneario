import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TicketPedido } from '../../data-access/pedido-model';
import { TicketPedidoVista } from './ticket-pedido';

const TICKET = {
  ticketPublicId: 'abcdef12-3456-7890-abcd-ef1234567890',
  fechaTicket: '2026-12-11T13:20:00',
  ubicacion: 'Carpa 12',
  lineas: [{ producto: 'Hamburguesa', cantidad: 2, precioUnitario: 18500, subtotal: 37000 }],
  subtotal: 37000,
  descuentoPorcentaje: 10,
  descuentoMonto: 3700,
  total: 33300,
  metodoPago: 'EFECTIVO',
  empleado: null,
} as unknown as TicketPedido;

describe('TicketPedidoVista', () => {
  let fixture: ComponentFixture<TicketPedidoVista>;
  const texto = (selector: string) =>
    (fixture.nativeElement as HTMLElement).querySelector(selector)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  beforeEach(() => {
    fixture = TestBed.createComponent(TicketPedidoVista);
    fixture.componentRef.setInput('ticket', TICKET);
    fixture.detectChanges();
  });

  it('muestra el código corto, el descuento y el total', () => {
    expect(texto('.codigo')).toBe('abcdef12');
    expect(texto('.ticket__totales')).toContain('Descuento por efectivo (10 %)');
    expect(texto('.ticket__total')).toContain('33.300');
  });

  it('debajo del producto repite la cantidad y el precio, para las pantallas chicas', () => {
    expect(texto('.ticket__unitario')).toContain('2 ×');
    expect(texto('.ticket__unitario')).toContain('18.500');
  });
});
