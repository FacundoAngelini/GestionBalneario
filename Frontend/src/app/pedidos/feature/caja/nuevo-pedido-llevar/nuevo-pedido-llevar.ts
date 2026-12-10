import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { formatoPrecio } from '../../../../core/utils/moneda';
import { Producto } from '../../../../productos/data-access/producto-model';
import { ProductoService } from '../../../../productos/data-access/producto-service';
import { RecursoInventario } from '../../../../recursos/data-access/recurso-model';
import { RecursoService } from '../../../../recursos/data-access/recurso-service';
import { Dialogos } from '../../../../shared/mensaje-dialog/dialogos';
import { ErroresPedido } from '../../../data-access/errores-pedido';
import {
  PedidoPresencialRequest,
  PedidoPresencialResponse,
  TipoLugar,
} from '../../../data-access/pedido-model';
import { PedidoService } from '../../../data-access/pedido-service';
import { lineasDeSeleccion, ResumenCuenta } from '../../../ui/resumen-cuenta/resumen-cuenta';
import {
  aDetallesRequest,
  LineaSeleccion,
  SelectorProductos,
} from '../../../ui/selector-productos/selector-productos';

/** Cómo se paga un pedido para llevar: ahora (efectivo o posnet) o lo cobra el repartidor al entregar. */
export type FormaDePago = 'EFECTIVO' | 'MERCADO_PAGO' | 'AL_ENTREGAR';

const OPCIONES_PAGO: { valor: FormaDePago; titulo: string; ayuda: string }[] = [
  { valor: 'EFECTIVO', titulo: 'Paga ahora en efectivo', ayuda: 'Se cobra en el momento, con el descuento por efectivo, y entra a cocina.' },
  { valor: 'MERCADO_PAGO', titulo: 'Paga ahora con posnet', ayuda: 'Se cobra en el momento con el posnet y entra a cocina.' },
  { valor: 'AL_ENTREGAR', titulo: 'Paga el repartidor al entregar', ayuda: 'Entra a cocina sin cobrar; el cobro lo hace quien reparte.' },
];

/** Formulario del cajero para cargar un pedido para llevar a una carpa o sombrilla. */
@Component({
  selector: 'app-nuevo-pedido-llevar',
  imports: [SelectorProductos, ResumenCuenta],
  templateUrl: './nuevo-pedido-llevar.html',
  styleUrl: './nuevo-pedido-llevar.css',
})
export class NuevoPedidoLlevar {
  private readonly pedidosApi = inject(PedidoService);
  private readonly recursosApi = inject(RecursoService);
  private readonly productosApi = inject(ProductoService);
  private readonly errores = inject(ErroresPedido);
  private readonly dialogos = inject(Dialogos);

  readonly creado = output<PedidoPresencialResponse>();

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly opcionesPago = OPCIONES_PAGO;
  protected readonly tipo = signal<TipoLugar>('CARPA');
  protected readonly recursos = signal<RecursoInventario[]>([]);
  protected readonly cargandoRecursos = signal(true);
  protected readonly errorRecursos = signal(false);
  protected readonly recursoId = signal('');
  protected readonly productos = signal<Producto[]>([]);
  protected readonly cargandoProductos = signal(true);
  protected readonly errorProductos = signal(false);
  protected readonly seleccion = signal<LineaSeleccion[]>([]);
  protected readonly forma = signal<FormaDePago>('EFECTIVO');
  protected readonly procesando = signal(false);

  protected readonly lineas = computed(() => lineasDeSeleccion(this.seleccion()));
  protected readonly ayudaPago = computed(() => OPCIONES_PAGO.find((o) => o.valor === this.forma())?.ayuda ?? '');
  protected readonly puedeCrear = computed(
    () => !this.procesando() && this.recursoId() !== '' && this.seleccion().length > 0,
  );

  constructor() {
    this.cargarRecursos();
    this.productosApi.listar({ disponible: true }).subscribe({
      next: (productos) => {
        this.productos.set(productos);
        this.cargandoProductos.set(false);
      },
      error: () => {
        this.errorProductos.set(true);
        this.cargandoProductos.set(false);
      },
    });
  }

  protected etiquetaRecurso(recurso: RecursoInventario): string {
    return recurso.tipo === 'CARPA'
      ? `Carpa ${recurso.numero}${recurso.pasillo !== null ? ` — Pasillo ${recurso.pasillo}` : ''}`
      : `Sombrilla ${recurso.numero}`;
  }

  protected elegirTipo(tipo: TipoLugar): void {
    if (this.procesando() || tipo === this.tipo()) return;
    this.tipo.set(tipo);
    this.recursoId.set('');
    this.cargarRecursos();
  }

  protected elegirRecurso(evento: Event): void {
    this.recursoId.set((evento.target as HTMLSelectElement).value);
  }

  protected async crear(): Promise<void> {
    if (!this.puedeCrear()) return;
    const recurso = this.recursos().find((r) => r.publicId === this.recursoId());
    const lugar = recurso ? this.etiquetaRecurso(recurso) : 'el lugar elegido';
    const pago = OPCIONES_PAGO.find((o) => o.valor === this.forma())?.titulo.toLowerCase();
    if (!(await this.dialogos.confirmar('Cargar pedido', `${lugar}: ${pago}. ¿Querés cargar el pedido?`))) return;

    this.procesando.set(true);
    try {
      const respuesta = await firstValueFrom(this.pedidosApi.crearPresencial(this.armarPedido()));
      this.seleccion.set([]);
      this.recursoId.set('');
      this.creado.emit(respuesta);
    } catch (error) {
      if (!(error instanceof HttpErrorResponse)) throw error;
      await this.errores.mostrar(error, 'crear');
    } finally {
      this.procesando.set(false);
    }
  }

  // Nunca se envían importes: el total y el descuento los calcula el backend
  private armarPedido(): PedidoPresencialRequest {
    const base = {
      tipoPedido: this.tipo(),
      recursoPublicId: this.recursoId(),
      pedidos: aDetallesRequest(this.seleccion()),
    };
    const forma = this.forma();
    return forma === 'AL_ENTREGAR' ? { ...base, pagaAlEntregar: true } : { ...base, metodoPago: forma };
  }

  private cargarRecursos(): void {
    this.cargandoRecursos.set(true);
    this.errorRecursos.set(false);
    this.recursos.set([]);
    const tipo = this.tipo();
    this.recursosApi.inventario(tipo).subscribe({
      next: (lista) => {
        if (tipo !== this.tipo()) return;
        this.recursos.set([...lista].sort((a, b) => a.numero - b.numero));
        this.cargandoRecursos.set(false);
      },
      error: () => {
        if (tipo !== this.tipo()) return;
        this.errorRecursos.set(true);
        this.cargandoRecursos.set(false);
      },
    });
  }
}
