import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { ROUTE_SEGMENTS } from '../../../core/constants/route-segments.constants';
import {
  INTENTOS_MAXIMOS_CONSULTA_PAGO,
  INTERVALO_CONSULTA_PAGO_MS,
  MINUTOS_VIGENCIA_LINK_PAGO,
} from '../../../core/constants/pagos.constants';
import { mensajeAmigable } from '../../../core/utils/errores';
import { formatoPrecio } from '../../../core/utils/moneda';
import { EstadoPagoService } from '../../data-access/estado-pago';
import {
  esPublicId,
  esTipoOperacion,
  OperacionPago,
  RetornoMercadoPago,
  TipoOperacionPago,
} from '../../data-access/estado-pago-model';

/** consultando: esperando al webhook · sin-confirmar: se llegó al tope de intentos sin cambios. */
type Fase = 'consultando' | 'confirmado' | 'no-completado' | 'sin-confirmar' | 'invalido' | 'error';

@Component({
  selector: 'app-resultado-pago',
  imports: [RouterLink, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './resultado-pago.html',
  styleUrl: './resultado-pago.css',
})
export class ResultadoPago {
  private readonly estadoPago = inject(EstadoPagoService);
  private readonly route = inject(ActivatedRoute);

  // De la URL de vuelta se leen solo tipo e id, para saber qué consultar.
  // status, collection_status y el resto de los parámetros de Mercado Pago no se usan.
  private readonly parametros = this.route.snapshot.queryParamMap;
  private readonly tipoUrl = this.parametros.get('tipo');
  private readonly idUrl = this.parametros.get('id');

  protected readonly retorno: RetornoMercadoPago =
    this.route.snapshot.data['retorno'] ?? 'exitoso';
  protected readonly tipo: TipoOperacionPago | null = esTipoOperacion(this.tipoUrl) ? this.tipoUrl : null;
  protected readonly formatoPrecio = formatoPrecio;

  protected readonly fase = signal<Fase>('consultando');
  protected readonly operacion = signal<OperacionPago | null>(null);
  protected readonly error = signal('');
  protected readonly intentos = signal(0);

  protected readonly codigo = computed(
    () => (this.operacion()?.publicId ?? this.idUrl ?? '').slice(0, 8).toUpperCase(),
  );
  protected readonly minutosVigencia = computed(() =>
    this.tipo ? MINUTOS_VIGENCIA_LINK_PAGO[this.tipo] : null,
  );
  protected readonly nombreOperacion = computed(() => (this.tipo === 'pedido' ? 'pedido' : 'reserva'));
  /** Terminación según el género: "la reserva" / "el pedido". */
  protected readonly letra = computed(() => (this.tipo === 'pedido' ? 'o' : 'a'));
  // Cada operación vuelve a su lista; sin tipo reconocido, al panel
  protected readonly destino = computed(() => {
    if (this.tipo === 'reserva') return `/${ROUTE_SEGMENTS.reservas}/${ROUTE_SEGMENTS.misReservas}`;
    if (this.tipo === 'pedido') return `/${ROUTE_SEGMENTS.pedidos}/${ROUTE_SEGMENTS.misPedidos}`;
    return `/${ROUTE_SEGMENTS.panel}`;
  });
  protected readonly textoDestino = computed(() => {
    if (this.tipo === 'reserva') return 'Ver mis reservas';
    if (this.tipo === 'pedido') return 'Ver mis pedidos';
    return 'Ir al inicio';
  });

  private temporizador: ReturnType<typeof setTimeout> | null = null;
  private consulta: Subscription | null = null;

  constructor() {
    inject(DestroyRef).onDestroy(() => this.detener());

    if (!this.tipo || !esPublicId(this.idUrl)) {
      this.fase.set('invalido');
      return;
    }
    this.consultar();
  }

  /** Empieza de nuevo la cuenta de intentos. */
  protected volverAConsultar(): void {
    this.detener();
    this.intentos.set(0);
    this.error.set('');
    this.fase.set('consultando');
    this.consultar();
  }

  private consultar(): void {
    if (!this.tipo || !esPublicId(this.idUrl)) return;
    this.intentos.update((n) => n + 1);

    this.consulta = this.estadoPago.consultar(this.tipo, this.idUrl).subscribe({
      next: (op) => {
        this.operacion.set(op);
        if (op.estado === 'confirmado') this.fase.set('confirmado');
        else if (op.estado === 'no-completado') this.fase.set('no-completado');
        else this.programarSiguiente();
      },
      error: (e: HttpErrorResponse) => {
        // Sin conexión o falla del servidor: puede ser pasajero, se sigue intentando
        if (e.status === 0 || e.status >= 500) {
          this.programarSiguiente();
          return;
        }
        this.error.set(
          e.status === 404
            ? `No encontramos ${this.letra() === 'a' ? 'esta' : 'este'} ${this.nombreOperacion()}.`
            : e.status === 403
              ? `Est${this.letra()} ${this.nombreOperacion()} no es de tu cuenta.`
              : mensajeAmigable(e, 'No pudimos consultar el estado del pago.'),
        );
        this.fase.set('error');
      },
    });
  }

  private programarSiguiente(): void {
    if (this.intentos() >= INTENTOS_MAXIMOS_CONSULTA_PAGO) {
      this.fase.set('sin-confirmar');
      return;
    }
    this.temporizador = setTimeout(() => this.consultar(), INTERVALO_CONSULTA_PAGO_MS);
  }

  private detener(): void {
    if (this.temporizador) clearTimeout(this.temporizador);
    this.temporizador = null;
    this.consulta?.unsubscribe();
    this.consulta = null;
  }
}
