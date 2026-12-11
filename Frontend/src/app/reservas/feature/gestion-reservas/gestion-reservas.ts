import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { form, FormField } from '@angular/forms/signals';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ROUTE_SEGMENTS } from '../../../core/constants/route-segments.constants';
import { formatoFecha, formatoFechaHora, formatoRango, hoyIso } from '../../../core/utils/fechas';
import { formatoPrecio } from '../../../core/utils/moneda';
import { ETIQUETA_MODALIDAD } from '../../../recursos/data-access/recurso-model';
import { PendientesReservas } from '../../data-access/pendientes-reservas';
import {
  CLASE_ESTADO,
  ReservaEstado,
  ETIQUETA_ESTADO_RESERVA,
  METODOS_COBRO,
  MetodoCobro,
  MINUTOS_PAGO_ONLINE,
  Reserva,
} from '../../data-access/reserva-model';
import { ReservaService } from '../../data-access/reserva-service';
import { HistorialReserva } from './historial-reservas/historial-reservas';
import { mensajeAmigable } from '../../../core/utils/errores';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { firstValueFrom } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { ROLES } from '../../../auth/data-access/roles.constants';

const POR_PAGINA = 20;
const MIN_MOTIVO = 5;
const MAX_MOTIVO = 300;
const ESTADOS: ReservaEstado[] = ['PENDIENTE', 'CONFIRMADA', 'FINALIZADA', 'CANCELADA', 'RECHAZADA', 'VENCIDA'];
const ESTADOS_COBRABLES: ReservaEstado[] = ['PENDIENTE', 'CONFIRMADA', 'FINALIZADA'];

type Vista = 'REVISAR' | 'PENDIENTES' | 'POR_COBRAR' | 'INGRESO' | 'TODAS';
type FiltroEstado = 'TODOS' | ReservaEstado;

@Component({
  selector: 'app-gestion-reservas',
  imports: [FormField, RouterLink, HistorialReserva, MatCheckboxModule],
  templateUrl: './gestion-reservas.html',
  styleUrl: './gestion-reservas.css',
})
export class GestionReservas {
  private readonly reservaService = inject(ReservaService);
  private readonly contador = inject(PendientesReservas);
  private readonly snackBar = inject(MatSnackBar);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthClient);

  // El carpero consulta las reservas, pero no tiene ninguna acción
  protected readonly soloLectura = computed(() => !this.auth.esPersonal());

  protected readonly etiquetaEstado = ETIQUETA_ESTADO_RESERVA;
  protected readonly claseEstado = CLASE_ESTADO;
  protected readonly etiquetaModalidad = ETIQUETA_MODALIDAD;
  protected readonly formatoPrecio = formatoPrecio;
  protected readonly formatoRango = formatoRango;
  protected readonly formatoFechaHora = formatoFechaHora;
  protected readonly estados = ESTADOS;
  protected readonly minMotivo = MIN_MOTIVO;
  protected readonly metodosCobro = METODOS_COBRO;

  protected readonly reservas = signal<Reserva[] | null>(null); // null = todavía no cargó
  protected readonly cargando = signal(false);
  protected readonly errorCarga = signal('');
  protected readonly vista = signal<Vista>(this.auth.esPersonal() ? 'PENDIENTES' : 'INGRESO');  
  protected readonly procesando = signal<string | null>(null); // publicId de la reserva en trámite
  private readonly limite = signal(POR_PAGINA);
  private readonly descuento = signal(0);

  // Filtros de la pestaña "Todas"
  protected readonly filtros = signal({ texto: '', estado: 'TODOS' as FiltroEstado });
  protected readonly f = form(this.filtros);

  // Motivo de una anulación de cobro
  protected readonly datosMotivo = signal({ motivo: '' });
  protected readonly fm = form(this.datosMotivo);
  protected readonly motivoValido = computed(() => {
    const largo = this.datosMotivo().motivo.trim().length;
    return largo >= MIN_MOTIVO && largo <= MAX_MOTIVO;
  });
  /** C.6d: al anular, si hay que devolverle el dinero al cliente. Destildado por defecto. */
  protected readonly devolverDinero = signal(false);
  /** Solo ADMIN y GERENTE ven la pantalla de pagos a devolver. */
  protected readonly puedeVerPagosADevolver = computed(() => this.auth.tieneAlgunRol([ROLES.ADMIN, ROLES.GERENTE]));
  protected readonly rutaPagosADevolver = `/${ROUTE_SEGMENTS.pagosADevolver}`;
  protected readonly motivoLargo = computed(() => this.datosMotivo().motivo.trim().length > MAX_MOTIVO);

  // Cobro en curso: reserva y medio elegido (tarjeta y Mercado Pago, con el posnet)
  protected readonly cobrandoId = signal<string | null>(null);
  protected readonly datosCobro = signal<{ metodo: MetodoCobro }>({ metodo: 'EFECTIVO' });
  protected readonly fc = form(this.datosCobro);
  protected readonly esEfectivo = computed(() => this.datosCobro().metodo === 'EFECTIVO');

  // Resolución de un aviso "Requiere revisión": reserva, motivo y el detalle del último aviso
  protected readonly revisandoId = signal<string | null>(null);
  protected readonly datosRevision = signal({ motivo: '' });
  protected readonly fr = form(this.datosRevision);
  protected readonly ultimoAviso = signal<string | null>(null);
  protected readonly revisionValida = computed(() => {
    const largo = this.datosRevision().motivo.trim().length;
    return largo >= MIN_MOTIVO && largo <= MAX_MOTIVO;
  });
  protected readonly revisionLarga = computed(() => this.datosRevision().motivo.trim().length > MAX_MOTIVO);

  private readonly dialogos = inject(Dialogos);
  protected readonly anulandoId = signal<string | null>(null); // reserva cuyo cobro se está anulando

  // Las más antiguas primero: son las que vencen antes
  protected readonly pendientes = computed(() =>
    (this.reservas() ?? [])
      .filter((r) => r.estadoReserva === 'PENDIENTE')
      .sort((a, b) =>
        (a.fechaCreacion ?? a.fechaInicio).localeCompare(b.fechaCreacion ?? b.fechaInicio),
      ),
  );

  // Con un aviso sin resolver (pago tardío, cochera cobrada sin carpa); las que empiezan antes, primero
  protected readonly revisar = computed(() =>
    (this.reservas() ?? [])
      .filter((r) => r.requiereRevision)
      .sort((a, b) => a.fechaInicio.localeCompare(b.fechaInicio)),
  );

  // Confirmadas o terminadas que todavía no se cobraron; las que empiezan antes, primero
  protected readonly porCobrar = computed(() =>
    (this.reservas() ?? [])
      .filter((r) => ['CONFIRMADA', 'FINALIZADA'].includes(r.estadoReserva) && !r.cobro)
      .sort((a, b) => a.fechaInicio.localeCompare(b.fechaInicio)),
  );

    // Reservas que pueden estar llegando: pendientes o confirmadas que todavía no terminaron
  private readonly vigentes = computed(() => {
    const hoy = hoyIso();
    return (this.reservas() ?? []).filter(
      (r) => ['PENDIENTE', 'CONFIRMADA'].includes(r.estadoReserva) && r.fechaFin >= hoy,
    );
  });


  protected readonly vigentesHoy = computed(() => {
    const hoy = hoyIso();
    return this.vigentes().filter((r) => r.fechaInicio <= hoy);
  });


  private readonly ingreso = computed(() => {
    const buscado = this.filtros().texto.trim().toLowerCase();
    const base = buscado
      ? this.vigentes().filter((r) => this.textoBusqueda(r).includes(buscado))
      : this.vigentesHoy();
    return [...base].sort((a, b) => a.fechaInicio.localeCompare(b.fechaInicio));
  });

  private readonly filtradas = computed(() => {
    const { texto, estado } = this.filtros();
    const buscado = texto.trim().toLowerCase();
    return (this.reservas() ?? [])
      .filter((r) => estado === 'TODOS' || r.estadoReserva === estado)
      .filter((r) => !buscado || this.textoBusqueda(r).includes(buscado))
      .sort((a, b) => b.fechaInicio.localeCompare(a.fechaInicio));
  });

  private readonly lista = computed(() => {
    switch (this.vista()) {
      case 'REVISAR':
        return this.revisar();
      case 'PENDIENTES':
        return this.pendientes();
      case 'POR_COBRAR':
        return this.porCobrar();
      case 'INGRESO':
        return this.ingreso();
      case 'TODAS':
        return this.filtradas();
    }
  });
  protected readonly visibles = computed(() => this.lista().slice(0, this.limite()));
  protected readonly hayMas = computed(() => this.lista().length > this.limite());

  constructor() {
   
    effect(() => {
      this.vista();
      this.filtros();
      untracked(() => this.limite.set(POR_PAGINA));
    });
    if (!this.soloLectura()) {
      this.reservaService.configuracionPago().subscribe({
        next: (c) => this.descuento.set(c.descuentoEfectivo),
        error: () => this.descuento.set(0),
      });
    }
    effect(() => {
      const n = this.contador.cantidad();
      untracked(() => {
        if (this.reservas() !== null && !this.cargando() && this.procesando() === null && n !== this.pendientes().length) {
          this.cargar();
        }
      });
    });
    this.cargar();

    const buscar = inject(ActivatedRoute).snapshot.queryParamMap.get('buscar');
    if (buscar) {
      this.filtros.update((f) => ({ ...f, texto: buscar }));
      this.vista.set('TODAS');
    }
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.errorCarga.set('');
    this.reservaService.todas().subscribe({
      next: (lista) => {
        this.reservas.set(lista);
        this.cargando.set(false);
        this.contador.fijar(this.pendientes().length);
      },
      error: (e: HttpErrorResponse) => {
        this.cargando.set(false);
        this.errorCarga.set(this.mensajeDeError(e));
      },
    });
  }

  protected verMas(): void {
    this.limite.update((l) => l + POR_PAGINA);
  }

  // ---- Datos de cada tarjeta ----
  protected titulo(r: Reserva): string {
    const nombres = (r.recursosDetalle ?? []).map((x) => x.nombre);
    return nombres.length > 0 ? nombres.join(', ') : 'Reserva';
  }

  protected nombresDe(lista: Reserva[]): string {
    return lista.flatMap((r) => (r.recursosDetalle ?? []).map((x) => x.nombre)).join(', ');
  }

  protected codigo(r: Reserva): string {
    return r.publicId.slice(0, 8);
  }

  protected formatoDni(dni: number | null | undefined): string {
    return dni ? dni.toLocaleString('es-AR') : '';
  }

  protected esCobrable(r: Reserva): boolean {
    return ESTADOS_COBRABLES.includes(r.estadoReserva) && !r.cobro;
  }

  /** Lo que se cobra con el medio elegido: el descuento se aplica solo en efectivo (lo calcula el backend). */
  protected montoACobrar(r: Reserva): number {
    if (!this.esEfectivo()) return r.montoTotal ?? 0;
    return Math.round((r.montoTotal ?? 0) * (100 - this.descuento())) / 100;
  }

  protected descuentoDe(r: Reserva): number {
    return (r.montoTotal ?? 0) - this.montoACobrar(r);
  }

  protected hayDescuento(): boolean {
    return this.descuento() > 0;
  }

  protected porcentajeDescuento(): number {
    return this.descuento();
  }

  
  protected huella(r: Reserva): string {
    return `${r.estadoReserva}|${r.cobro?.fecha ?? ''}`;
  }

  /** Plazo de una reserva pendiente: online a los 15 minutos; en el balneario, al terminar el día de inicio. */
  protected vencimiento(r: Reserva): { texto: string; urgente: boolean } | null {
    if (r.estadoReserva !== 'PENDIENTE') return null;

    if (r.pagoOnline) {
      return {
        texto: `Esperando el pago online con Mercado Pago (vence a los ${MINUTOS_PAGO_ONLINE} minutos de creada)`,
        urgente: false,
      };
    }
    const hoy = hoyIso();
    if (r.fechaInicio < hoy) {
      return { texto: 'Paga en el balneario · no se presentó, se libera en instantes', urgente: true };
    }
    if (r.fechaInicio === hoy) {
      return { texto: 'Paga en el balneario · vence hoy a las 24 h si no se presenta', urgente: true };
    }
    return {
      texto: `Paga en el balneario · vence al terminar el ${formatoFecha(r.fechaInicio)} si no se presenta`,
      urgente: false,
    };
  }

  /** Aviso para las confirmadas o terminadas que siguen sin cobrarse. */
  protected avisoDeCobro(r: Reserva): string | null {
    if (r.cobro || !['CONFIRMADA', 'FINALIZADA'].includes(r.estadoReserva)) return null;
    if (r.estadoReserva === 'FINALIZADA') return 'La reserva terminó sin cobrarse';
    return r.fechaInicio <= hoyIso() ? 'La reserva ya empezó y no está cobrada' : null;
  }

 /** Lo que ve quien atiende en la entrada: si la reserva puede ingresar hoy. */
  protected veredicto(r: Reserva): { texto: string; clase: string } | null {
    if (r.estadoReserva === 'PENDIENTE') {
      return r.pagoOnline
        ? { texto: 'Esperando el pago online', clase: 'estado--pendiente' }
        : { texto: 'Paga al llegar: cobrar antes de ingresar', clase: 'estado--pendiente' };
    }
    if (r.estadoReserva !== 'CONFIRMADA') return null;
    if (r.fechaInicio > hoyIso()) {
      return { texto: `Empieza el ${formatoFecha(r.fechaInicio)}`, clase: 'estado--finalizada' };
    }
    return r.cobro
      ? { texto: 'Puede ingresar', clase: 'estado--confirmada' }
      : { texto: 'Falta cobrar antes de ingresar', clase: 'estado--pendiente' };
  }

  private textoBusqueda(r: Reserva): string {
    return [
      r.clienteNombre ?? '',
      String(r.clienteDni ?? ''),
      this.codigo(r),
      ...(r.recursosDetalle ?? []).map((x) => x.nombre),
    ]
      .join(' ')
      .toLowerCase();
  }

  // ---- Acciones ----
  protected confirmar(reserva: Reserva): void {
    this.procesando.set(reserva.publicId);
    this.reservaService.confirmar(reserva.publicId).subscribe({
      next: (actualizada) => this.terminar(actualizada, 'Reserva confirmada'),
      error: (e: HttpErrorResponse) => this.fallar(e),
    });
  }


  protected verComprobante(reserva: Reserva): void {
    void this.router.navigateByUrl(`/${ROUTE_SEGMENTS.reservas}/${ROUTE_SEGMENTS.comprobante}/${reserva.publicId}`);
  }

  protected async pedirRechazo(reserva: Reserva): Promise<void> {
    const confirmado = await this.dialogos.confirmar(
      'Rechazar la solicitud',
      `¿Rechazar la solicitud de ${reserva.clienteNombre}?\n${this.titulo(reserva)} · ${formatoRango(reserva.fechaInicio, reserva.fechaFin)}\n\n` +
        'Los recursos se liberan. Esta acción no se puede deshacer.',
      'Sí, rechazar',
    );
    if (!confirmado) return;

    this.procesando.set(reserva.publicId);
    this.reservaService.rechazar(reserva.publicId).subscribe({
      next: (actualizada) => this.terminar(actualizada, 'Solicitud rechazada'),
      error: (e: HttpErrorResponse) => this.fallar(e),
    });
  }

  
  protected async pedirCancelacion(reserva: Reserva): Promise<void> {
    this.procesando.set(reserva.publicId);
    let cocheras: Reserva[];
    try {
      cocheras = await firstValueFrom(this.reservaService.cocherasDependientes(reserva.publicId));
    } catch (e) {
      this.fallar(e as HttpErrorResponse);
      return;
    }
    this.procesando.set(null);

    const aviso =
      cocheras.length > 0
        ? `\n\nTambién se cancela la cochera asociada (${this.nombresDe(cocheras)}): sin carpa ni sombrilla, no puede mantenerse.`
        : '';
    const confirmado = await this.dialogos.confirmar(
      'Cancelar la reserva',
      `¿Cancelar la reserva confirmada de ${reserva.clienteNombre}?\n${this.titulo(reserva)} · ${formatoRango(reserva.fechaInicio, reserva.fechaFin)}\n\n` +
        `Los recursos se liberan.${aviso}\n\nEsta acción no se puede deshacer.`,
      'Sí, cancelar',
      'Volver',
    );
    if (!confirmado) return;

    this.procesando.set(reserva.publicId);
    this.reservaService.cancelarAdministrativa(reserva.publicId, cocheras.length > 0).subscribe({
      next: () => {
        this.procesando.set(null);
        this.snackBar.open('Reserva cancelada', 'Cerrar', { duration: 5000 });
        this.cargar(); // también pudo cambiar una cochera asociada
      },
      error: (e: HttpErrorResponse) => this.fallar(e),
    });
  }

  protected pedirCobro(reserva: Reserva): void {
    this.anulandoId.set(null);
    this.revisandoId.set(null);
    this.datosCobro.set({ metodo: 'EFECTIVO' });
    this.cobrandoId.set(reserva.publicId);
  }

  protected descartarCobro(): void {
    this.cobrandoId.set(null);
  }

  protected confirmarCobro(reserva: Reserva): void {
    if (this.cobrandoId() !== reserva.publicId) return;
    this.procesando.set(reserva.publicId);
    this.reservaService.registrarCobro(reserva.publicId, this.datosCobro().metodo).subscribe({
      next: () => {
        this.procesando.set(null);
        this.cobrandoId.set(null);
        this.contador.refrescar();
        this.snackBar.open('Cobro registrado', 'Cerrar', { duration: 5000 });
        this.verComprobante(reserva);
      },
      error: (e: HttpErrorResponse) => this.fallar(e),
    });
  }

  protected pedirAnulacion(reserva: Reserva): void {
    this.cobrandoId.set(null);
    this.revisandoId.set(null);
    this.datosMotivo.set({ motivo: '' });
    this.devolverDinero.set(false);
    this.anulandoId.set(reserva.publicId);
  }

  protected descartarAnulacion(): void {
    this.anulandoId.set(null);
  }

  protected confirmarAnulacion(): void {
    const id = this.anulandoId();
    if (!id || !this.motivoValido()) return;
    this.procesando.set(id);
    const devolver = this.devolverDinero();
    this.reservaService.anularCobro(id, this.datosMotivo().motivo.trim(), devolver).subscribe({
      next: (actualizada) =>
        this.terminar(actualizada, devolver ? 'Cobro anulado: quedó en Pagos a devolver' : 'Cobro anulado'),
      error: (e: HttpErrorResponse) => this.fallar(e),
    });
  }

  /**
   * Por dónde se devolvería, como aproximación para la ayuda: el backend decide con el id del pago de Mercado
   * Pago, que el frontend no tiene. Pago online elegido y cobrado con Mercado Pago = online.
   */
  protected dondeSeDevolveria(r: Reserva): string {
    return r.pagoOnline && r.cobro?.metodoPago === 'MERCADO_PAGO'
      ? 'Se devuelve desde el panel de Mercado Pago.'
      : 'Se devuelve por el mismo medio con que se cobró (caja o posnet).';
  }

  protected pedirResolucion(reserva: Reserva): void {
    this.anulandoId.set(null);
    this.cobrandoId.set(null);
    this.datosRevision.set({ motivo: '' });
    this.ultimoAviso.set(null);
    this.revisandoId.set(reserva.publicId);
    // El detalle del aviso está en el historial: se muestra el último sin resolver
    this.reservaService.historial(reserva.publicId).subscribe({
      next: (eventos) => {
        if (this.revisandoId() !== reserva.publicId) return;
        const aviso = [...eventos].reverse().find((e) => e.accion === 'REQUIERE_REVISION');
        this.ultimoAviso.set(aviso?.detalle ?? null);
      },
      error: () => this.ultimoAviso.set(null),
    });
  }

  protected descartarResolucion(): void {
    this.revisandoId.set(null);
  }

  protected confirmarResolucion(): void {
    const id = this.revisandoId();
    if (!id || !this.revisionValida()) return;
    this.procesando.set(id);
    this.reservaService.resolverRevision(id, this.datosRevision().motivo.trim()).subscribe({
      next: (actualizada) => this.terminar(actualizada, 'Aviso marcado como resuelto'),
      error: (e: HttpErrorResponse) => this.fallar(e),
    });
  }

  // Una reserva modificada: se reemplaza en la lista con lo que devolvió el backend
  private terminar(actualizada: Reserva, mensaje: string): void {
    this.reservas.update((lista) =>
      (lista ?? []).map((r) => (r.publicId === actualizada.publicId ? actualizada : r)),
    );
    this.contador.fijar(this.pendientes().length);
    this.procesando.set(null);
    this.anulandoId.set(null);
    this.revisandoId.set(null);
    this.snackBar.open(mensaje, 'Cerrar', { duration: 5000 });
  }

  private fallar(e: HttpErrorResponse): void {
    this.procesando.set(null);
    this.anulandoId.set(null);
    this.cobrandoId.set(null);
    this.revisandoId.set(null);
    void this.dialogos.avisar('error', 'No se pudo completar la acción', this.mensajeDeError(e));
    this.cargar(); // el estado pudo haber cambiado (por ejemplo, si venció)
  }

   private mensajeDeError(e: HttpErrorResponse): string {
    return mensajeAmigable(e, 'Ocurrió un error inesperado. Intentá de nuevo');
  }
}