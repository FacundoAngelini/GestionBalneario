import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { formatoPrecio } from '../../../../core/utils/moneda';
import { Producto } from '../../../../productos/data-access/producto-model';
import { irAMercadoPago } from '../../../../reservas/feature/confirmar-solicitud/confirmar-solicitud';
import { Dialogos } from '../../../../shared/mensaje-dialog/dialogos';
import { ErroresPedido } from '../../../data-access/errores-pedido';
import { ETIQUETA_TIPO_PEDIDO, Pedido, PedidoOnlineRequest } from '../../../data-access/pedido-model';
import { PedidoService } from '../../../data-access/pedido-service';
import { lineasDeSeleccion, ResumenCuenta, totalDeLineas } from '../../../ui/resumen-cuenta/resumen-cuenta';
import { aDetallesRequest, LineaSeleccion } from '../../../ui/selector-productos/selector-productos';
import { MenuCliente } from '../menu-cliente/menu-cliente';
import { LugarPedido } from '../pedido-cliente';

/**
 * Pedir a la carpa o sombrilla (F.6): menú, carrito y lugar. Al confirmar crea el pedido online y lleva a
 * Mercado Pago (10 minutos para pagar). El cliente sale del token (clienteId) y el lugar, de sus reservas.
 */
@Component({
  selector: 'app-nuevo-pedido',
  imports: [MenuCliente, ResumenCuenta, RouterLink],
  templateUrl: './nuevo-pedido.html',
  styleUrl: './nuevo-pedido.css',
})
export class NuevoPedido {
  private readonly pedidos = inject(PedidoService);
  private readonly errores = inject(ErroresPedido);
  private readonly dialogos = inject(Dialogos);

  readonly productos = input.required<readonly Producto[]>();
  readonly lugares = input.required<readonly LugarPedido[]>();
  /** false mientras se consultan las reservas o si fallaron: no se puede pedir, pero tampoco falta una reserva. */
  readonly lugaresListos = input(true);
  readonly clienteId = input.required<string | null>();
  /** Pedido creado sin link de pago (no debería pasar): la pantalla lo muestra en "Mis pedidos". */
  readonly creadoSinLink = output<Pedido>();

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly etiquetaTipo = ETIQUETA_TIPO_PEDIDO;

  protected readonly seleccion = signal<LineaSeleccion[]>([]);
  protected readonly lugarId = signal<string | null>(null);
  protected readonly carritoAbierto = signal(false);
  protected readonly enviando = signal(false);

  protected readonly lineas = computed(() => lineasDeSeleccion(this.seleccion()));
  protected readonly total = computed(() => totalDeLineas(this.lineas()));
  protected readonly cantidad = computed(() => this.seleccion().reduce((s, l) => s + l.cantidad, 0));
  protected readonly lugarElegido = computed(
    () => this.lugares().find((l) => l.publicId === this.lugarId()) ?? null,
  );
  /** Mismas condiciones que el backend: al menos un producto, un lugar y el cliente. */
  protected readonly puedeEnviar = computed(
    () => this.cantidad() > 0 && this.lugarElegido() !== null && !!this.clienteId() && !this.enviando(),
  );

  constructor() {
    // Con un solo lugar posible, queda elegido; si el elegido deja de estar, se borra
    effect(() => {
      const lugares = this.lugares();
      const actual = this.lugarId();
      if (actual && !lugares.some((l) => l.publicId === actual)) this.lugarId.set(null);
      if (!actual && lugares.length === 1) this.lugarId.set(lugares[0].publicId);
    });
    // Sin productos, el carrito se cierra
    effect(() => {
      if (this.cantidad() === 0) this.carritoAbierto.set(false);
    });
  }

  protected quitarLinea(productoId: string): void {
    this.seleccion.update((lista) => lista.filter((l) => l.producto.publicId !== productoId));
  }

  protected confirmar(): void {
    const lugar = this.lugarElegido();
    const clienteId = this.clienteId();
    if (!this.puedeEnviar() || !lugar || !clienteId) return;

    const request: PedidoOnlineRequest = {
      tipoPedido: lugar.tipo,
      recursoPublicId: lugar.publicId,
      clienteId,
      pedidos: aDetallesRequest(this.seleccion()),
    };
    this.enviando.set(true);
    this.pedidos.crearOnline(request).subscribe({
      next: (pedido) => {
        this.seleccion.set([]);
        if (pedido.linkPago) {
          irAMercadoPago.abrir(pedido.linkPago);
          return; // sigue "enviando" hasta que el navegador cambia de página
        }
        this.enviando.set(false);
        void this.dialogos.avisar(
          'advertencia',
          'Pedido creado sin link de pago',
          'Tu pedido quedó registrado, pero no pudimos abrir Mercado Pago. Revisá tu mail: ahí está el botón para pagar.',
        );
        this.creadoSinLink.emit(pedido);
      },
      error: (e: HttpErrorResponse) => {
        this.enviando.set(false);
        void this.errores.mostrar(e, 'crear');
      },
    });
  }
}
