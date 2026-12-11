import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { hoyIso } from '../../../core/utils/fechas';
import { DevolucionCliente } from '../../../pagos/data-access/pago-a-devolver-model';
import { PagoADevolverService } from '../../../pagos/data-access/pago-a-devolver-service';
import { Producto } from '../../../productos/data-access/producto-model';
import { ProductoService } from '../../../productos/data-access/producto-service';
import { Reserva } from '../../../reservas/data-access/reserva-model';
import { ReservaService } from '../../../reservas/data-access/reserva-service';
import { irAMercadoPago } from '../../../reservas/feature/confirmar-solicitud/confirmar-solicitud';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { actualizacionPeriodica } from '../../data-access/actualizacion-periodica';
import { ErroresPedido } from '../../data-access/errores-pedido';
import { Pedido } from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { INTERVALO_MIS_PEDIDOS_MS } from '../../data-access/pedidos.constants';
import { NuevoPedido } from './nuevo-pedido/nuevo-pedido';
import { esPedidoEnCurso, lugaresParaPedir, msParaPagar } from './pedido-cliente';
import { TarjetaMiPedido } from './tarjeta-mi-pedido/tarjeta-mi-pedido';

export type VistaMisPedidos = 'pedir' | 'seguimiento';

/** Cada cuánto avanza la cuenta regresiva del plazo para pagar. */
export const TICK_CUENTA_REGRESIVA_MS = 1000;

/**
 * Cliente (F.6): pedir a su carpa o sombrilla y seguir sus pedidos. Todo con el JWT del cliente:
 * GET /pedidos/mios (solo los suyos), sus reservas para elegir el lugar y sus devoluciones de pedidos.
 * La pestaña va en la URL (?vista=pedir|seguimiento).
 */
@Component({
  selector: 'app-mis-pedidos',
  imports: [NuevoPedido, TarjetaMiPedido],
  templateUrl: './mis-pedidos.html',
  styleUrl: './mis-pedidos.css',
})
export class MisPedidos {
  private readonly auth = inject(AuthClient);
  private readonly pedidos = inject(PedidoService);
  private readonly productoService = inject(ProductoService);
  private readonly reservaService = inject(ReservaService);
  private readonly pagoADevolverService = inject(PagoADevolverService);
  private readonly errores = inject(ErroresPedido);
  private readonly dialogos = inject(Dialogos);
  private readonly snackBar = inject(MatSnackBar);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly clienteId = this.auth.publicId;

  private readonly vistaUrl = this.route.snapshot.queryParamMap.get('vista');
  protected readonly vista = signal<VistaMisPedidos>(this.vistaUrl === 'seguimiento' ? 'seguimiento' : 'pedir');

  // ---- Menú y lugares (pestaña "Pedir") ----
  protected readonly productos = signal<Producto[] | null>(null);
  protected readonly errorProductos = signal(false);
  private readonly reservas = signal<Reserva[] | null>(null);
  protected readonly errorReservas = signal(false);
  /** Sin esta respuesta no se sabe si puede pedir: no hay que decirle que le falta una reserva. */
  protected readonly reservasListas = computed(() => this.reservas() !== null);
  protected readonly lugares = computed(() => lugaresParaPedir(this.reservas() ?? [], hoyIso()));

  // ---- Seguimiento ----
  protected readonly lista = actualizacionPeriodica(() => this.pedidos.misPedidos(), {
    intervaloMs: INTERVALO_MIS_PEDIDOS_MS,
  });
  protected readonly procesando = signal<string | null>(null);
  /** Hora actual para la cuenta regresiva; avanza solo mientras hay un pedido con plazo. */
  protected readonly ahora = signal(Date.now());
  private readonly devoluciones = signal<DevolucionCliente[]>([]);
  private readonly devolucionesPorPedido = computed(() => {
    const mapa = new Map<string, DevolucionCliente[]>();
    for (const d of this.devoluciones()) {
      if (d.origen !== 'PEDIDO' || !d.origenPublicId) continue;
      mapa.set(d.origenPublicId, [...(mapa.get(d.origenPublicId) ?? []), d]);
    }
    return mapa;
  });

  protected readonly enCurso = computed(() =>
    (this.lista.datos() ?? []).filter((p) => esPedidoEnCurso(p, this.ahora())),
  );
  protected readonly anteriores = computed(() =>
    (this.lista.datos() ?? []).filter((p) => !esPedidoEnCurso(p, this.ahora())),
  );
  private readonly conPlazo = computed(() =>
    (this.lista.datos() ?? []).some((p) => p.estadoPedido === 'PENDIENTE_PAGO' && !!p.vencimientoPago),
  );
  private readonly vencidosSinPagar = computed(
    () => (this.lista.datos() ?? []).filter((p) => msParaPagar(p, this.ahora()) === 0).length,
  );

  constructor() {
    this.cargarMenu();
    this.cargarReservas();
    this.cargarDevoluciones();

    // La cuenta regresiva corre solo si hay pedidos con plazo
    effect((alLimpiar) => {
      if (!this.conPlazo()) return;
      this.ahora.set(Date.now());
      const reloj = setInterval(() => this.ahora.set(Date.now()), TICK_CUENTA_REGRESIVA_MS);
      alLimpiar(() => clearInterval(reloj));
    });

    // Al vencer un plazo se consulta enseguida (el backend lo cancela en menos de un minuto)
    effect(() => {
      if (this.vencidosSinPagar() > 0) untracked(() => this.lista.refrescar());
    });

    // Sin pestaña en la URL: si hay un pedido sin pagar en curso, se abre el seguimiento
    if (!this.vistaUrl) {
      const abrirSeguimiento = effect(() => {
        const datos = this.lista.datos();
        if (datos === null) return;
        if (datos.some((p) => (msParaPagar(p, Date.now()) ?? 0) > 0)) untracked(() => this.vista.set('seguimiento'));
        abrirSeguimiento.destroy(); // decide una sola vez, con la primera respuesta
      });
    }
  }

  protected cambiarVista(vista: VistaMisPedidos): void {
    this.vista.set(vista);
    void this.router.navigate([], { relativeTo: this.route, queryParams: { vista }, replaceUrl: true });
    if (vista === 'seguimiento') this.lista.refrescar();
  }

  protected cargarMenu(): void {
    this.errorProductos.set(false);
    this.productoService.disponibles().subscribe({
      next: (lista) => this.productos.set(lista),
      error: () => this.errorProductos.set(true),
    });
  }

  protected cargarReservas(): void {
    const id = this.clienteId();
    if (!id) return;
    this.errorReservas.set(false);
    this.reservaService.misReservas(id).subscribe({
      next: (lista) => this.reservas.set(lista),
      error: () => this.errorReservas.set(true),
    });
  }

  private cargarDevoluciones(): void {
    this.pagoADevolverService.misDevoluciones().subscribe({
      next: (lista) => this.devoluciones.set(lista),
      error: () => this.devoluciones.set([]), // no es crítico: sin estas líneas, la pantalla sigue sirviendo
    });
  }

  protected devolucionesDe(p: Pedido): DevolucionCliente[] {
    return this.devolucionesPorPedido().get(p.publicId) ?? [];
  }

  /** Pedido creado sin link de pago: se muestra en el seguimiento. */
  protected alCrearSinLink(): void {
    this.cambiarVista('seguimiento');
  }

  protected pagar(p: Pedido): void {
    if (p.linkPago) irAMercadoPago.abrir(p.linkPago);
  }

  protected async cancelar(p: Pedido): Promise<void> {
    const confirmado = await this.dialogos.confirmar(
      'Cancelar pedido',
      'Si ya pagaste con Mercado Pago, no lo canceles: esperá unos segundos a que se confirme. ¿Cancelamos el pedido?',
      'Cancelar pedido',
    );
    if (!confirmado) return;
    this.procesando.set(p.publicId);
    this.pedidos.cancelar(p.publicId).subscribe({
      next: () => {
        this.procesando.set(null);
        this.snackBar.open('Pedido cancelado', 'Cerrar', { duration: 5000 });
        this.lista.refrescar();
      },
      error: (e: HttpErrorResponse) => {
        this.procesando.set(null);
        void this.errores.mostrar(e, 'cancelar');
        this.lista.refrescar();
      },
    });
  }
}
