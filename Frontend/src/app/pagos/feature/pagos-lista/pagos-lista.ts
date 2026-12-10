import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { form, FormField } from '@angular/forms/signals';
import { MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { RouterLink } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { ROLES } from '../../../auth/data-access/roles.constants';
import { ROUTE_SEGMENTS } from '../../../core/constants/route-segments.constants';
import { mensajeAmigable } from '../../../core/utils/errores';
import { aIso, desdeIso, formatoFecha } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { ETIQUETA_METODO_PAGO, MetodoPago } from '../../../reservas/data-access/reserva-model';
import {
  CLASE_ESTADO_PAGO,
  codigoOrigen,
  ETIQUETA_ESTADO_PAGO,
  ETIQUETA_TIPO_PAGO,
  FILTROS_ESTADO,
  FILTROS_VACIOS,
  FiltrosPagos,
  marcaDevolucion,
  Pagina,
  PagoResumen,
  rangoFechasInvalido,
} from '../../data-access/pago-model';
import { PagoService } from '../../data-access/pago-service';

const METODOS: MetodoPago[] = ['EFECTIVO', 'TARJETA', 'TRANSFERENCIA', 'MERCADO_PAGO'];

/**
 * Pagos (C.7): listado paginado en el servidor, con filtros por fecha, tipo, método y estado.
 * ADMIN y GERENTE ven todos y eligen el tipo; ADMINISTRACION ve los de reservas y CAJERO los de pedidos
 * (el backend fija el tipo, así que el selector no se muestra).
 */
@Component({
  selector: 'app-pagos-lista',
  imports: [FormField, RouterLink, MatDatepickerModule],
  // Mismo calendario que Pagos a devolver y el catálogo
  providers: [provideNativeDateAdapter(), { provide: MAT_DATE_LOCALE, useValue: 'es-AR' }],
  templateUrl: './pagos-lista.html',
  styleUrl: './pagos-lista.css',
})
export class PagosLista {
  private readonly servicio = inject(PagoService);
  private readonly auth = inject(AuthClient);

  protected readonly etiquetaTipo = ETIQUETA_TIPO_PAGO;
  protected readonly etiquetaEstado = ETIQUETA_ESTADO_PAGO;
  protected readonly claseEstado = CLASE_ESTADO_PAGO;
  protected readonly etiquetaMetodo = ETIQUETA_METODO_PAGO;
  protected readonly filtrosEstado = FILTROS_ESTADO;
  protected readonly metodos = METODOS;
  protected readonly codigoOrigen = codigoOrigen;
  protected readonly marcaDevolucion = marcaDevolucion;
  protected readonly formatoFecha = formatoFecha;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly rutaPagos = `/${ROUTE_SEGMENTS.pagos}`;

  /** Solo ADMIN y GERENTE ven los dos tipos; al resto el backend le fija uno. */
  protected readonly eligeTipo = computed(() => this.auth.tieneAlgunRol([ROLES.ADMIN, ROLES.GERENTE]));
  protected readonly alcance = computed(() => {
    if (this.eligeTipo()) return null;
    return this.auth.tieneAlgunRol([ROLES.ADMINISTRACION]) ? 'Pagos de reservas' : 'Pagos de pedidos';
  });

  protected readonly filtros = signal<FiltrosPagos>({ ...FILTROS_VACIOS });
  protected readonly f = form(this.filtros);
  // En pantallas chicas, el calendario se muestra en un modal (como en el catálogo)
  protected readonly esMovil =
    typeof window !== 'undefined' && window.matchMedia('(max-width: 40rem)').matches;
  protected readonly fechaDesde = computed(() => desdeIso(this.filtros().fechaDesde));
  protected readonly fechaHasta = computed(() => desdeIso(this.filtros().fechaHasta));
  protected readonly fechasInvalidas = computed(() => rangoFechasInvalido(this.filtros()));
  protected readonly hayFiltros = computed(() => {
    const x = this.filtros();
    return !!(x.fechaDesde || x.fechaHasta || x.tipo || x.metodo || x.estado);
  });

  protected readonly pagina = signal(0);
  protected readonly resultado = signal<Pagina<PagoResumen> | null>(null); // null = todavía no cargó
  protected readonly cargando = signal(false);
  protected readonly errorCarga = signal('');
  private pedidoActual = 0; // descarta respuestas viejas si se cambian los filtros rápido

  constructor() {
    // Cambiar un filtro vuelve a la primera página y pide de nuevo
    effect(() => {
      const filtros = this.filtros();
      untracked(() => {
        this.pagina.set(0);
        if (!rangoFechasInvalido(filtros)) this.cargar();
      });
    });
  }

  protected cargar(): void {
    const id = ++this.pedidoActual;
    this.cargando.set(true);
    this.errorCarga.set('');
    this.servicio.listar(this.filtros(), this.pagina()).subscribe({
      next: (r) => {
        if (id !== this.pedidoActual) return;
        this.resultado.set(r);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        if (id !== this.pedidoActual) return;
        this.cargando.set(false);
        this.errorCarga.set(
          e.status === 403
            ? 'No tenés permiso para ver estos pagos.'
            : mensajeAmigable(e, 'No se pudieron cargar los pagos. Intentá de nuevo.'),
        );
      },
    });
  }

  protected irAPagina(pagina: number): void {
    const total = this.resultado()?.totalPaginas ?? 0;
    if (pagina < 0 || pagina >= total || pagina === this.pagina()) return;
    this.pagina.set(pagina);
    this.cargar();
  }

  protected elegirFecha(campo: 'fechaDesde' | 'fechaHasta', fecha: Date | null): void {
    this.filtros.update((x) => ({ ...x, [campo]: fecha ? aIso(fecha) : '' }));
  }

  protected limpiarFiltros(): void {
    this.filtros.set({ ...FILTROS_VACIOS });
  }
}
