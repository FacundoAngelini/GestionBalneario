import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { form, FormField } from '@angular/forms/signals';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { aIso, formatoFecha, formatoRango } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import {
  ETIQUETA_MODALIDAD,
  ETIQUETA_TIPO_RECURSO,
  RecursoCatalogo,
} from '../../../recursos/data-access/recurso-model';
import { totalRecurso } from '../../data-access/periodo-reserva';
import {
  DIAS_ANTICIPACION_PAGO_EN_BALNEARIO,
  ETIQUETA_ESTADO_RESERVA,
  HORAS_PARA_CANCELAR,
  MINUTOS_PAGO_ONLINE,
  Reserva,
  ReservaRequest,
  TEXTO_PAGO,
} from '../../data-access/reserva-model';
import { ReservaService } from '../../data-access/reserva-service';
import { SeleccionReserva } from '../../data-access/seleccion-reserva';

export type FormaPago = 'ONLINE' | 'BALNEARIO';

/** Redirección a Mercado Pago (aparte para poder reemplazarla en los tests). */
export const irAMercadoPago = { abrir: (url: string): void => window.location.assign(url) };

/** Último día de inicio con el que se puede pagar en el balneario (hoy + 2 días). */
export function limitePagoEnBalneario(hoy = new Date()): string {
  return aIso(new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() + DIAS_ANTICIPACION_PAGO_EN_BALNEARIO));
}

interface ReservaCreada {
  reserva: Reserva;
  nombres: string;
}

interface Resultado {
  creadas: ReservaCreada[];
  noCreadas: string; // nombres de lo que no se pudo solicitar ( si salió todo bien)
  motivo: string;
}

@Component({
  selector: 'app-confirmar-solicitud',
  imports: [FormField, RouterLink],
  templateUrl: './confirmar-solicitud.html',
  styleUrl: './confirmar-solicitud.css',
})
export class ConfirmarSolicitud {
  private readonly auth = inject(AuthClient);
  private readonly reservaService = inject(ReservaService);
  protected readonly seleccion = inject(SeleccionReserva);

  protected readonly etiquetaTipo = ETIQUETA_TIPO_RECURSO;
  protected readonly etiquetaModalidad = ETIQUETA_MODALIDAD;
  protected readonly etiquetaEstado = ETIQUETA_ESTADO_RESERVA;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly formatoRango = formatoRango;
  protected readonly horasCancelar = HORAS_PARA_CANCELAR;
  protected readonly textoPago = TEXTO_PAGO;
  protected readonly minutosOnline = MINUTOS_PAGO_ONLINE;
  protected readonly diasBalneario = DIAS_ANTICIPACION_PAGO_EN_BALNEARIO;

  // Forma de pago elegida por el cliente
  protected readonly modelo = signal<{ formaPago: FormaPago }>({ formaPago: 'ONLINE' });
  protected readonly f = form(this.modelo);

  // Misma regla que el backend: en el balneario solo si empieza dentro de los próximos 2 días
  protected readonly puedePagarEnBalneario = computed(() => {
    const p = this.seleccion.periodo();
    return p !== null && p.fechaInicio <= limitePagoEnBalneario();
  });
  protected readonly fechaLimiteBalneario = computed(() => formatoFecha(limitePagoEnBalneario()));
  protected readonly esOnline = computed(() => this.modelo().formaPago === 'ONLINE');

  protected readonly enviando = signal(false);
  protected readonly errorEnvio = signal('');
  protected readonly resultado = signal<Resultado | null>(null);

  // Si el token es de antes de la Fase 0, no trae el ID del cliente: hay que iniciar sesión de nuevo
  private readonly clienteId = this.auth.publicId;
  protected readonly sinIdCliente = computed(() => this.clienteId() === null);

  protected readonly periodoTexto = computed(() => {
    const p = this.seleccion.periodo();
    if (!p) return '';
    const dias = this.seleccion.dias();
    return `${formatoRango(p.fechaInicio, p.fechaFin)} (${dias} ${dias === 1 ? 'día' : 'días'})`;
  });

  protected readonly modalidadTexto = computed(() => {
    const p = this.seleccion.periodo();
    return p ? ETIQUETA_MODALIDAD[p.modalidad] : '';
  });

  // Cada recurso con su total, calculado con la regla del backend
  protected readonly lineas = computed(() => {
    const p = this.seleccion.periodo();
    if (!p) return [];
    const dias = this.seleccion.dias();
    return this.seleccion.elegidos().map((recurso) => ({
      recurso,
      total: totalRecurso(recurso, p.modalidad, p.fechaInicio, dias) ?? 0,
    }));
  });

  protected readonly puedeEnviar = computed(
    () =>
      this.seleccion.periodo() !== null &&
      !this.sinIdCliente() &&
      !this.enviando() &&
      (this.esOnline() || this.puedePagarEnBalneario()),
  );

  constructor() {
    // Si las fechas no permiten pagar en el balneario, queda elegido el pago online
    effect(() => {
      if (!this.puedePagarEnBalneario() && this.modelo().formaPago === 'BALNEARIO') {
        this.modelo.set({ formaPago: 'ONLINE' });
      }
    });
  }

  protected async confirmar(evento: Event): Promise<void> {
    evento.preventDefault();

    const periodo = this.seleccion.periodo();
    const clienteId = this.clienteId();

    if (!periodo || !clienteId || !this.puedeEnviar()) return;

    this.enviando.set(true);
    this.errorEnvio.set('');

    const recursos = this.seleccion.elegidos();
    const pedido: ReservaRequest = {
      clientePublicId: clienteId,
      fechaInicio: periodo.fechaInicio,
      fechaFin: periodo.fechaFin,
      modalidad: periodo.modalidad,
      recursosPublicIds: recursos.map((r) => r.publicId),
    };

    try {
      if (this.esOnline()) {
        // La reserva queda pendiente y se paga en Mercado Pago; la vuelta la muestra /pago-exitoso (o fallido)
        const checkout = await firstValueFrom(this.reservaService.checkoutOnline(pedido));
        this.seleccion.limpiar();
        irAMercadoPago.abrir(checkout.urlMercadoPago);
        return; // sigue "enviando" hasta que el navegador cambia de página
      }

      const reserva = await firstValueFrom(this.reservaService.reservarSinPago(pedido));
      this.seleccion.limpiar();
      this.resultado.set({
        creadas: [{ reserva, nombres: this.nombres(recursos) }],
        noCreadas: '',
        motivo: '',
      });
      this.enviando.set(false);
    } catch (error) {
      this.errorEnvio.set(this.mensajeDeError(error));
      this.enviando.set(false);
    }
  }

  private nombres(recursos: RecursoCatalogo[]): string {
    return recursos.map((r) => r.nombre).join(', ');
  }

  private mensajeDeError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 0) return 'No se pudo conectar con el servidor';
      if (error.status === 403) {
        return 'No tenés permiso para hacer esta reserva. Cerrá sesión y volvé a ingresar.';
      }
      if (error.status === 409) {
        return 'Alguno de los recursos ya no está libre. Volvé al catálogo y buscá de nuevo.';
      }
      if (error.error?.message) return error.error.message;
    }
    return 'Ocurrió un error inesperado. Intentá de nuevo';
  }
}