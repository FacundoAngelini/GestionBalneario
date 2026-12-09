import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Producto } from '../../../../productos/data-access/producto-model';
import { MenuCliente } from './menu-cliente';

const producto = (cambios: Partial<Producto>): Producto => ({
  publicId: 'p1',
  nombre: 'Licuado',
  precio: 5000,
  categoria: 'BEBIDAS_FRIAS',
  productoDisponible: true,
  fotoUrl: null,
  ...cambios,
});

describe('MenuCliente', () => {
  let fixture: ComponentFixture<MenuCliente>;
  let raiz: HTMLElement;

  function abrir(productos: Producto[]) {
    fixture = TestBed.createComponent(MenuCliente);
    fixture.componentRef.setInput('productos', productos);
    fixture.detectChanges();
    raiz = fixture.nativeElement as HTMLElement;
  }

  const boton = (etiqueta: string) =>
    raiz.querySelector(`button[aria-label="${etiqueta}"]`) as HTMLButtonElement | null;

  it('muestra la foto del producto y, sin foto, la imagen de reemplazo', () => {
    abrir([
      producto({ publicId: 'p1', nombre: 'Licuado', fotoUrl: 'https://res.cloudinary.com/x/licuado.webp' }),
      producto({ publicId: 'p2', nombre: 'Tostado', categoria: 'COMIDA_CALIENTE' }),
    ]);
    const img = raiz.querySelector('img') as HTMLImageElement;
    expect(img.getAttribute('src')).toBe('https://res.cloudinary.com/x/licuado.webp');
    expect(img.alt).toBe('Licuado');
    expect(raiz.querySelectorAll('[data-reemplazo]').length).toBe(1);
  });

  it('si la foto no carga, usa la imagen de reemplazo', () => {
    abrir([producto({ fotoUrl: 'https://res.cloudinary.com/x/rota.webp' })]);
    raiz.querySelector('img')!.dispatchEvent(new Event('error'));
    fixture.detectChanges();
    expect(raiz.querySelector('img')).toBeNull();
    expect(raiz.querySelector('[data-reemplazo]')).not.toBeNull();
  });

  it('agrupa por categoría y filtra con los chips', () => {
    abrir([producto({ publicId: 'p1' }), producto({ publicId: 'p2', nombre: 'Tostado', categoria: 'COMIDA_CALIENTE' })]);
    expect(raiz.querySelectorAll('.menu-cliente__grupo').length).toBe(2);
    const chip = [...raiz.querySelectorAll('.chip')].find((c) => c.textContent?.includes('Comida caliente')) as HTMLButtonElement;
    chip.click();
    fixture.detectChanges();
    expect(raiz.querySelectorAll('.menu-cliente__grupo').length).toBe(1);
    expect(raiz.textContent).toContain('Tostado');
    expect(raiz.textContent).not.toContain('Licuado');
  });

  it('suma y resta cantidades en la selección', () => {
    abrir([producto({})]);
    boton('Agregar Licuado')!.click();
    fixture.detectChanges();
    boton('Agregar uno de Licuado')!.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.seleccion()).toEqual([{ producto: producto({}), cantidad: 2 }]);
    boton('Quitar uno de Licuado')!.click();
    boton('Quitar uno de Licuado')!.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.seleccion()).toEqual([]);
    expect(boton('Agregar Licuado')).not.toBeNull();
  });

  it('un producto agotado dice "Agotado" y no se puede agregar', () => {
    abrir([producto({ productoDisponible: false })]);
    expect(raiz.textContent).toContain('Agotado');
    expect(boton('Agregar Licuado')!.disabled).toBe(true);
  });

  it('deshabilitado no deja agregar', () => {
    abrir([producto({})]);
    fixture.componentRef.setInput('deshabilitado', true);
    fixture.detectChanges();
    expect(boton('Agregar Licuado')!.disabled).toBe(true);
  });
});
