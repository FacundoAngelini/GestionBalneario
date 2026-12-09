import { HttpErrorResponse } from '@angular/common/http';
import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, of, Subject, throwError } from 'rxjs';
import { ActualizacionPeriodica, actualizacionPeriodica } from './actualizacion-periodica';

const INTERVALO = 1000;
let fuente: () => Observable<number>;
const activa = signal(true);

@Component({ template: '' })
class Anfitrion {
  readonly lista: ActualizacionPeriodica<number> = actualizacionPeriodica(() => fuente(), {
    intervaloMs: INTERVALO,
    activa,
  });
}

let oculto = false;
function cambiarVisibilidad(estaOculto: boolean): void {
  oculto = estaOculto;
  document.dispatchEvent(new Event('visibilitychange'));
}

describe('actualizacionPeriodica', () => {
  let fixture: ComponentFixture<Anfitrion>;
  let llamadas: number;

  function crear(): ActualizacionPeriodica<number> {
    fixture = TestBed.createComponent(Anfitrion);
    TestBed.tick();
    return fixture.componentInstance.lista;
  }

  beforeEach(() => {
    vi.useFakeTimers();
    oculto = false;
    activa.set(true);
    Object.defineProperty(document, 'hidden', { configurable: true, get: () => oculto });
    llamadas = 0;
    fuente = () => of(++llamadas);
  });

  afterEach(() => {
    fixture?.destroy();
    vi.useRealTimers();
  });

  it('consulta al entrar y después en cada intervalo', () => {
    const lista = crear();
    expect(llamadas).toBe(1);
    expect(lista.datos()).toBe(1);
    expect(lista.ultimaActualizacion()).not.toBeNull();

    vi.advanceTimersByTime(INTERVALO * 2);
    expect(llamadas).toBe(3);
    expect(lista.datos()).toBe(3);
    expect(lista.cargando()).toBe(false);
  });

  it('con la pestaña oculta no consulta y al volver consulta enseguida', () => {
    const lista = crear();
    cambiarVisibilidad(true);
    TestBed.tick();
    expect(lista.pausada()).toBe(true);

    vi.advanceTimersByTime(INTERVALO * 5);
    expect(llamadas).toBe(1);

    cambiarVisibilidad(false);
    TestBed.tick();
    expect(lista.pausada()).toBe(false);
    expect(llamadas).toBe(2);
  });

  it('con activa en false no consulta', () => {
    const lista = crear();
    activa.set(false);
    TestBed.tick();
    vi.advanceTimersByTime(INTERVALO * 3);
    expect(llamadas).toBe(1);
    expect(lista.pausada()).toBe(true);
  });

  it('no superpone consultas: si la anterior no terminó, saltea la vuelta', () => {
    const pendiente = new Subject<number>();
    let pedidos = 0;
    fuente = () => {
      pedidos++;
      return pendiente;
    };
    const lista = crear();
    vi.advanceTimersByTime(INTERVALO * 3);
    expect(pedidos).toBe(1);
    expect(lista.cargando()).toBe(true);

    pendiente.next(7);
    pendiente.complete();
    expect(lista.datos()).toBe(7);
    expect(lista.cargando()).toBe(false);
  });

  it('un error no corta el ciclo ni borra los datos', () => {
    let falla = false;
    fuente = () => (falla ? throwError(() => new HttpErrorResponse({ status: 500 })) : of(++llamadas));
    const lista = crear();
    falla = true;
    vi.advanceTimersByTime(INTERVALO);
    expect(lista.error()?.status).toBe(500);
    expect(lista.datos()).toBe(1);

    falla = false;
    vi.advanceTimersByTime(INTERVALO);
    expect(lista.error()).toBeNull();
    expect(lista.datos()).toBe(2);
  });

  it('refrescar consulta ya', () => {
    const lista = crear();
    lista.refrescar();
    TestBed.tick();
    expect(llamadas).toBe(2);
  });

  it('deja de consultar al destruir el componente', () => {
    crear();
    fixture.destroy();
    vi.advanceTimersByTime(INTERVALO * 5);
    expect(llamadas).toBe(1);
  });
});
