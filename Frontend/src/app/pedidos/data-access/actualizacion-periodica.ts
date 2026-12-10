import { HttpErrorResponse } from '@angular/common/http';
import {
  assertInInjectionContext,
  computed,
  DestroyRef,
  DOCUMENT,
  effect,
  inject,
  Signal,
  signal,
  untracked,
} from '@angular/core';
import { Observable, Subscription } from 'rxjs';

export interface OpcionesActualizacion {
  /** Cada cuánto se vuelve a consultar (ver pedidos.constants.ts). */
  intervaloMs: number;
  /** Opcional: mientras sea false no se consulta (por ejemplo, con un formulario abierto). */
  activa?: Signal<boolean>;
}

export interface ActualizacionPeriodica<T> {
  /** Última respuesta buena; null hasta la primera. Un error no la borra. */
  readonly datos: Signal<T | null>;
  readonly cargando: Signal<boolean>;
  /** Error de la última consulta; vuelve a null con la siguiente que salga bien. */
  readonly error: Signal<HttpErrorResponse | null>;
  readonly ultimaActualizacion: Signal<Date | null>;
  /** true con la pestaña oculta o con `activa` en false. */
  readonly pausada: Signal<boolean>;
  /** Consulta ya y, si está corriendo, el próximo intervalo cuenta desde ahora. */
  refrescar(): void;
}

/**
 * Lista que se actualiza sola (cocina, reparto, mesas). Llamarla en el constructor de un componente:
 * - consulta al entrar y después cada `intervaloMs`;
 * - con la pestaña oculta no consulta, y al volver consulta enseguida;
 * - no superpone consultas: si la anterior no terminó, se saltea esa vuelta;
 * - un error no corta el ciclo;
 * - se limpia sola al destruir el componente.
 */
export function actualizacionPeriodica<T>(
  fuente: () => Observable<T>,
  opciones: OpcionesActualizacion,
): ActualizacionPeriodica<T> {
  assertInInjectionContext(actualizacionPeriodica);
  const documento = inject(DOCUMENT);
  const destroyRef = inject(DestroyRef);

  const datos = signal<T | null>(null);
  const cargando = signal(false);
  const error = signal<HttpErrorResponse | null>(null);
  const ultimaActualizacion = signal<Date | null>(null);
  const visible = signal(!documento.hidden);
  const reinicio = signal(0);
  const corriendo = computed(() => visible() && (opciones.activa?.() ?? true));

  let enCurso: Subscription | null = null;

  const consultar = (): void => {
    if (enCurso && !enCurso.closed) return;
    cargando.set(true);
    enCurso = fuente().subscribe({
      next: (valor) => {
        datos.set(valor);
        error.set(null);
        ultimaActualizacion.set(new Date());
      },
      error: (e: HttpErrorResponse) => {
        error.set(e);
        cargando.set(false);
      },
      complete: () => cargando.set(false),
    });
  };

  const alCambiarVisibilidad = () => visible.set(!documento.hidden);
  documento.addEventListener('visibilitychange', alCambiarVisibilidad);

  effect((alLimpiar) => {
    reinicio();
    if (!corriendo()) return;
    untracked(consultar);
    const temporizador = setInterval(() => untracked(consultar), opciones.intervaloMs);
    alLimpiar(() => clearInterval(temporizador));
  });

  destroyRef.onDestroy(() => {
    documento.removeEventListener('visibilitychange', alCambiarVisibilidad);
    enCurso?.unsubscribe();
  });

  return {
    datos: datos.asReadonly(),
    cargando: cargando.asReadonly(),
    error: error.asReadonly(),
    ultimaActualizacion: ultimaActualizacion.asReadonly(),
    pausada: computed(() => !corriendo()),
    refrescar: () => {
      if (untracked(corriendo)) reinicio.update((n) => n + 1);
      else consultar();
    },
  };
}
