import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AjusteZoom, ESCALA_MAXIMA, ZoomImagen } from './zoom-imagen';

interface Tamanios {
  marco: { ancho: number; alto: number };
  imagen: { ancho: number; alto: number };
}

describe('ZoomImagen', () => {
  let fixture: ComponentFixture<ZoomImagen>;
  let componente: ZoomImagen;

  const raiz = () => fixture.nativeElement as HTMLElement;
  const boton = (etiqueta: string) => raiz().querySelector(`button[aria-label="${etiqueta}"]`) as HTMLButtonElement;
  const marco = () => raiz().querySelector('.zoom__marco') as HTMLElement;
  const imagen = () => raiz().querySelector('img') as HTMLImageElement;

  // jsdom no calcula tamaños: se fijan a mano. El marco empieza en (0, 0).
  const fijarTamanios = ({ marco: m, imagen: i }: Tamanios) => {
    Object.defineProperty(marco(), 'clientWidth', { configurable: true, value: m.ancho });
    Object.defineProperty(marco(), 'clientHeight', { configurable: true, value: m.alto });
    Object.defineProperty(imagen(), 'offsetWidth', { configurable: true, value: i.ancho });
    Object.defineProperty(imagen(), 'offsetHeight', { configurable: true, value: i.alto });
    vi.spyOn(marco(), 'getBoundingClientRect').mockReturnValue({
      left: 0, top: 0, width: m.ancho, height: m.alto, right: m.ancho, bottom: m.alto, x: 0, y: 0, toJSON: () => ({}),
    } as DOMRect);
  };

  const crear = (ajuste: AjusteZoom, tamanios: Tamanios) => {
    fixture = TestBed.createComponent(ZoomImagen);
    fixture.componentRef.setInput('src', 'https://img/mapa.jpg');
    fixture.componentRef.setInput('alt', 'Mapa del balneario');
    fixture.componentRef.setInput('ajuste', ajuste);
    componente = fixture.componentInstance;
    fixture.detectChanges();
    fijarTamanios(tamanios);
    imagen().dispatchEvent(new Event('load'));
    fixture.detectChanges();
  };

  const puntero = (tipo: string, id: number, x: number, y: number) => {
    const e = new Event(tipo, { bubbles: true, cancelable: true }) as unknown as Record<string, unknown>;
    Object.assign(e, { pointerId: id, clientX: x, clientY: y, pointerType: 'touch', button: 0 });
    marco().dispatchEvent(e as unknown as Event);
    fixture.detectChanges();
  };

  const arrastrar = (desde: [number, number], hasta: [number, number]) => {
    puntero('pointerdown', 1, ...desde);
    puntero('pointermove', 1, ...hasta);
    puntero('pointerup', 1, ...hasta);
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [ZoomImagen] }).compileComponents();
  });

  describe('ajuste contener (escritorio)', () => {
    // Imagen del mismo formato que el marco: lo llena entero
    beforeEach(() => crear('contener', { marco: { ancho: 400, alto: 300 }, imagen: { ancho: 400, alto: 300 } }));

    it('muestra la imagen con su texto alternativo y sin zoom', () => {
      expect(imagen().getAttribute('src')).toBe('https://img/mapa.jpg');
      expect(imagen().getAttribute('alt')).toBe('Mapa del balneario');
      expect(componente.escala()).toBe(1);
      expect(raiz().textContent).toContain('100%');
      expect(boton('Alejar').disabled).toBe(true);
      expect(boton('Restablecer el zoom').disabled).toBe(true);
    });

    it('los botones acercan, alejan y restablecen', () => {
      boton('Acercar').click();
      fixture.detectChanges();
      expect(componente.escala()).toBe(1.5);
      expect(raiz().textContent).toContain('150%');
      expect(imagen().style.transform).toContain('scale(1.5)');

      boton('Alejar').click();
      fixture.detectChanges();
      expect(componente.escala()).toBe(1);

      boton('Acercar').click();
      boton('Acercar').click();
      fixture.detectChanges(); // habilita Restablecer
      boton('Restablecer el zoom').click();
      fixture.detectChanges();
      expect(componente.escala()).toBe(1);
      expect(imagen().style.transform).toContain('translate(0px, 0px)');
    });

    it('no pasa del máximo', () => {
      for (let i = 0; i < 20; i++) boton('Acercar').click();
      fixture.detectChanges();

      expect(componente.escala()).toBe(ESCALA_MAXIMA);
      expect(boton('Acercar').disabled).toBe(true);
    });

    it('el pellizco con dos dedos agranda según la distancia', () => {
      puntero('pointerdown', 1, 150, 150);
      puntero('pointerdown', 2, 250, 150); // 100 px de separación
      puntero('pointermove', 2, 350, 150); // 200 px: el doble

      expect(componente.escala()).toBeCloseTo(2);

      puntero('pointerup', 1, 150, 150);
      puntero('pointerup', 2, 350, 150);
    });

    it('con zoom arrastra la imagen sin sacarla del marco', () => {
      boton('Acercar').click(); // 1.5: la imagen mide 600 × 450, sobran 100 px por lado en x y 75 en y
      fixture.detectChanges();

      arrastrar([200, 150], [260, 170]);
      expect(imagen().style.transform).toContain('translate(60px, 20px)');

      arrastrar([200, 150], [900, 900]);
      expect(imagen().style.transform).toContain('translate(100px, 75px)');
    });

    it('sin zoom, arrastrar no mueve la imagen', () => {
      arrastrar([200, 150], [260, 170]);

      expect(imagen().style.transform).toContain('translate(0px, 0px)');
    });

    it('el doble toque acerca y otro doble toque vuelve al tamaño original', () => {
      marco().dispatchEvent(new MouseEvent('dblclick', { clientX: 200, clientY: 150, bubbles: true }));
      fixture.detectChanges();
      expect(componente.escala()).toBe(2);

      marco().dispatchEvent(new MouseEvent('dblclick', { clientX: 200, clientY: 150, bubbles: true }));
      fixture.detectChanges();
      expect(componente.escala()).toBe(1);
    });
  });

  describe('límites con una imagen apaisada', () => {
    // Imagen 2:1 dentro de un marco 4:3: entera ocupa 400 × 200 y deja franjas vacías arriba y abajo
    beforeEach(() => crear('contener', { marco: { ancho: 400, alto: 300 }, imagen: { ancho: 400, alto: 200 } }));

    it('no deja arrastrar hacia el espacio vacío', () => {
      boton('Acercar').click(); // 1.5: 600 × 300, sobra solo el ancho
      fixture.detectChanges();

      arrastrar([200, 150], [900, 900]);

      expect(imagen().style.transform).toContain('translate(100px, 0px)');
    });
  });

  describe('ajuste al alto (celular)', () => {
    // Celular parado (360 × 640) y mapa 2:1: entero ocuparía 360 × 180
    const ESCALA_ALTO = 640 / 180;

    beforeEach(() => crear('alto', { marco: { ancho: 360, alto: 640 }, imagen: { ancho: 360, alto: 180 } }));

    it('arranca llenando el alto y lo muestra como 100%', () => {
      expect(componente.escala()).toBeCloseTo(ESCALA_ALTO);
      expect(componente.escalaInicial()).toBeCloseTo(ESCALA_ALTO);
      expect(raiz().textContent).toContain('100%');
      expect(boton('Restablecer el zoom').disabled).toBe(true);
    });

    it('con un dedo se recorre solo hacia los costados', () => {
      arrastrar([180, 320], [80, 400]);

      expect(imagen().style.transform).toContain('translate(-100px, 0px)');
    });

    it('no se pasa de los bordes del mapa', () => {
      // Mide 1280 de ancho: sobran 460 px por lado
      arrastrar([180, 320], [5000, 320]);
      expect(imagen().style.transform).toContain('translate(460px, 0px)');

      arrastrar([180, 320], [-9000, 320]);
      expect(imagen().style.transform).toContain('translate(-460px, 0px)');
    });

    it('restablecer vuelve al ajuste al alto', () => {
      arrastrar([180, 320], [80, 320]);
      boton('Acercar').click();
      fixture.detectChanges();

      boton('Restablecer el zoom').click();
      fixture.detectChanges();

      expect(componente.escala()).toBeCloseTo(ESCALA_ALTO);
      expect(imagen().style.transform).toContain('translate(0px, 0px)');
    });

    it('se puede alejar hasta ver el mapa entero', () => {
      for (let i = 0; i < 20; i++) boton('Alejar').click();
      fixture.detectChanges();

      expect(componente.escala()).toBe(1);
      expect(boton('Alejar').disabled).toBe(true);
    });

    it('deja acercar hasta el doble de la vista inicial', () => {
      for (let i = 0; i < 20; i++) boton('Acercar').click();
      fixture.detectChanges();

      expect(componente.escala()).toBeCloseTo(ESCALA_ALTO * 2);
      expect(raiz().textContent).toContain('200%');
    });

    it('al girar el celular recalcula el ajuste', () => {
      // Celular acostado: 640 × 360, el mapa entero ocupa 640 × 320
      fijarTamanios({ marco: { ancho: 640, alto: 360 }, imagen: { ancho: 640, alto: 320 } });
      window.dispatchEvent(new Event('resize'));
      fixture.detectChanges();

      expect(componente.escala()).toBeCloseTo(360 / 320);
    });
  });

  it('con ajuste al alto, una imagen vertical queda entera', () => {
    crear('alto', { marco: { ancho: 360, alto: 640 }, imagen: { ancho: 320, alto: 640 } });

    expect(componente.escala()).toBe(1);
  });
});
