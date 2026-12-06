import { HttpErrorResponse } from '@angular/common/http';
import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { Producto, ProductoRequest } from '../../data-access/producto-model';
import { ProductoForm } from './producto-form';

const GUARDADO: Producto = {
  publicId: 'abc-123',
  nombre: 'Café con leche',
  precio: 1500,
  categoria: 'DESAYUNO',
  productoDisponible: true,
};

@Component({
  imports: [ProductoForm],
  template: `
    <app-producto-form
      [guardar]="guardar"
      [conDisponibilidad]="conDisponibilidad()"
      (guardado)="guardados.push($event)"
    />
  `,
})
class Anfitrion {
  readonly conDisponibilidad = signal(true);
  readonly enviados: ProductoRequest[] = [];
  readonly guardados: Producto[] = [];
  respuesta: Observable<Producto> = of(GUARDADO);

  readonly guardar = (producto: ProductoRequest) => {
    this.enviados.push(producto);
    return this.respuesta;
  };
}

describe('ProductoForm', () => {
  let fixture: ComponentFixture<Anfitrion>;
  let anfitrion: Anfitrion;
  let raiz: HTMLElement;
  let avisar: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    avisar = vi.fn().mockResolvedValue(undefined);
    TestBed.configureTestingModule({
      imports: [Anfitrion],
      providers: [{ provide: Dialogos, useValue: { avisar } }],
    });

    fixture = TestBed.createComponent(Anfitrion);
    anfitrion = fixture.componentInstance;
    raiz = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  });

  function escribir(selector: string, valor: string) {
    const control = raiz.querySelector(selector) as HTMLInputElement | HTMLSelectElement;
    control.value = valor;
    control.dispatchEvent(new Event('input'));
    control.dispatchEvent(new Event('blur'));
    fixture.detectChanges();
  }

  function completar() {
    escribir('#nombre', '  Café con leche  ');
    escribir('#precio', '1500');
    escribir('#categoria', 'DESAYUNO');
  }

  function boton(): HTMLButtonElement {
    return raiz.querySelector('button[type="submit"]') as HTMLButtonElement;
  }

  async function enviar() {
    boton().click();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('deshabilita el botón mientras el formulario es inválido', () => {
    expect(boton().disabled).toBe(true);

    completar();
    expect(boton().disabled).toBe(false);

    escribir('#precio', '0');
    expect(boton().disabled).toBe(true);
    expect(raiz.textContent).toContain('El precio debe ser mayor a 0.');
  });

  it('al crear manda el nombre recortado y la disponibilidad, y avisa que se guardó', async () => {
    completar();
    await enviar();

    expect(anfitrion.enviados).toEqual([
      { nombre: 'Café con leche', precio: 1500, categoria: 'DESAYUNO', productoDisponible: true },
    ]);
    expect(anfitrion.guardados).toEqual([GUARDADO]);
    expect(avisar).not.toHaveBeenCalled();
  });

  it('al editar no muestra la casilla de disponibilidad ni la manda', async () => {
    anfitrion.conDisponibilidad.set(false);
    fixture.detectChanges();

    expect(raiz.querySelector('input[type="checkbox"]')).toBeNull();

    completar();
    await enviar();

    expect(anfitrion.enviados).toEqual([{ nombre: 'Café con leche', precio: 1500, categoria: 'DESAYUNO' }]);
  });

  it('un 409 muestra el nombre repetido en el campo, sin diálogo', async () => {
    anfitrion.respuesta = throwError(
      () => new HttpErrorResponse({ status: 409, error: { message: "Ya existe un producto con el nombre 'Café con leche'" } }),
    );
    completar();
    await enviar();

    expect(raiz.textContent).toContain('Ya existe un producto con ese nombre.');
    expect(avisar).not.toHaveBeenCalled();
    expect(anfitrion.guardados).toEqual([]);
  });

  it('otros errores abren el diálogo con el mensaje del backend', async () => {
    anfitrion.respuesta = throwError(
      () => new HttpErrorResponse({ status: 400, error: { message: 'Datos inválidos: precio: El precio debe ser mayor a 0.' } }),
    );
    completar();
    await enviar();

    expect(avisar).toHaveBeenCalledWith(
      'error',
      'No se pudo guardar el producto',
      'Datos inválidos: precio: El precio debe ser mayor a 0.',
    );
  });

  it('si el servidor no responde, el diálogo lo dice', async () => {
    anfitrion.respuesta = throwError(() => new HttpErrorResponse({ status: 0 }));
    completar();
    await enviar();

    expect(avisar).toHaveBeenCalledWith('error', 'No se pudo guardar el producto', 'No se pudo conectar con el servidor');
  });

  it('mide el nombre sin los espacios de las puntas, como el backend', () => {
    escribir('#nombre', 'a ');
    escribir('#precio', '1500');
    escribir('#categoria', 'DESAYUNO');

    expect(raiz.textContent).toContain('El nombre debe tener al menos 2 caracteres.');
    expect(boton().disabled).toBe(true);

    escribir('#nombre', '   ');
    expect(raiz.textContent).toContain('El nombre es obligatorio.');
    expect(boton().disabled).toBe(true);
  });

  it('muestra el contador del nombre y lo marca al llegar a 100', () => {
    const contador = () => raiz.querySelector('.producto-form__contador') as HTMLElement;
    expect(contador().textContent?.trim()).toBe('0/100');

    escribir('#nombre', 'x'.repeat(100));
    expect(contador().textContent?.trim()).toBe('100/100');
    expect(contador().classList).toContain('producto-form__contador--lleno');
  });

  it('muestra cómo se verá el precio con separador de miles', () => {
    escribir('#precio', '1500');
    expect(raiz.textContent?.replace(/\s/g, ' ')).toMatch(/Se verá como \$\s1\.500,00/);
  });
});
