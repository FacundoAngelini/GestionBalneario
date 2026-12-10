import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Producto } from '../../../productos/data-access/producto-model';
import { aDetallesRequest, LineaSeleccion, SelectorProductos } from './selector-productos';

const producto = (publicId: string, nombre: string, categoria: Producto['categoria'], disponible = true): Producto => ({
  publicId,
  nombre,
  precio: 1000,
  categoria,
  productoDisponible: disponible,
});

const PRODUCTOS = [
  producto('p1', 'Licuado', 'BEBIDAS_FRIAS'),
  producto('p2', 'Agua', 'BEBIDAS_FRIAS'),
  producto('p3', 'Tostado', 'COMIDA_CALIENTE', false),
];

describe('SelectorProductos', () => {
  let fixture: ComponentFixture<SelectorProductos>;
  const elemento = () => fixture.nativeElement as HTMLElement;
  const boton = (etiqueta: string) =>
    elemento().querySelector(`button[aria-label="${etiqueta}"]`) as HTMLButtonElement;
  const seleccion = (): LineaSeleccion[] => fixture.componentInstance.seleccion();

  beforeEach(async () => {
    fixture = TestBed.createComponent(SelectorProductos);
    fixture.componentRef.setInput('productos', PRODUCTOS);
    await fixture.whenStable();
  });

  it('agrupa por categoría, en el orden de las categorías y por nombre', () => {
    const titulos = [...elemento().querySelectorAll('.selector__categoria')].map((h) => h.textContent?.trim());
    expect(titulos).toEqual(['Comida caliente', 'Bebidas frías']);
    const nombres = [...elemento().querySelectorAll('.selector__nombre')].map((n) => n.textContent?.trim());
    expect(nombres).toEqual(['Tostado', 'Agua', 'Licuado']);
  });

  it('filtra por la categoría elegida', async () => {
    const chip = [...elemento().querySelectorAll('button.chip')].find((b) => b.textContent?.includes('Bebidas frías'));
    (chip as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(elemento().querySelectorAll('.selector__producto').length).toBe(2);
  });

  it('suma y resta cantidades', async () => {
    boton('Agregar uno de Licuado').click();
    boton('Agregar uno de Licuado').click();
    await fixture.whenStable();
    expect(seleccion()).toEqual([{ producto: PRODUCTOS[0], cantidad: 2 }]);

    boton('Quitar uno de Licuado').click();
    boton('Quitar uno de Licuado').click();
    await fixture.whenStable();
    expect(seleccion()).toEqual([]);
  });

  it('un producto agotado se ve como Agotado y no se puede sumar', () => {
    expect(elemento().textContent).toContain('Agotado');
    expect(boton('Agregar uno de Tostado').disabled).toBe(true);
  });

  it('arma las líneas como las pide el backend', () => {
    expect(aDetallesRequest([{ producto: PRODUCTOS[1], cantidad: 3 }])).toEqual([{ productoId: 'p2', cantidad: 3 }]);
  });
});
