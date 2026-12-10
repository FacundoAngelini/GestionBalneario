import {
  ChangeDetectionStrategy,
  Component,
  computed,
  ElementRef,
  HostListener,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

export const ESCALA_MINIMA = 1;
export const ESCALA_MAXIMA = 4;
const PASO_BOTONES = 0.5;
const ESCALA_DOBLE_TOQUE = 2;

/**
 * Cómo se ve la imagen al abrir y al restablecer:
 * - 'contener': entera dentro del marco.
 * - 'alto': llena el alto del marco; si es apaisada queda más ancha y se recorre hacia los costados.
 */
export type AjusteZoom = 'contener' | 'alto';

interface Punto {
  x: number;
  y: number;
}

const limitar = (valor: number, min: number, max: number) => Math.min(max, Math.max(min, valor));
const distancia = (a: Punto, b: Punto) => Math.hypot(a.x - b.x, a.y - b.y);
const medio = (a: Punto, b: Punto): Punto => ({ x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 });

/**
 * Muestra una imagen con zoom: pellizco y arrastre en el celular, rueda y arrastre con el mouse,
 * doble toque o doble clic, y botones para acercar, alejar y restablecer (sirven con teclado).
 * Sin librerías: Pointer Events y una transformación CSS.
 *
 * La escala 1 es la imagen entera dentro del marco. Los tamaños se leen sin transformaciones
 * (clientWidth y offsetWidth), porque el diálogo que la contiene se anima con una escala al abrir.
 */
@Component({
  selector: 'app-zoom-imagen',
  imports: [MatButtonModule, MatIconModule],
  templateUrl: './zoom-imagen.html',
  styleUrl: './zoom-imagen.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ZoomImagen {
  readonly src = input.required<string>();
  readonly alt = input.required<string>();
  readonly ajuste = input<AjusteZoom>('contener');

  protected readonly minima = ESCALA_MINIMA;

  readonly escala = signal(ESCALA_MINIMA);
  /** Escala al abrir y al restablecer: 1 con 'contener'; la que llena el alto con 'alto'. */
  readonly escalaInicial = signal(ESCALA_MINIMA);
  // Con 'alto' la escala inicial puede pasar de 4: siempre queda margen para acercar el doble
  protected readonly maxima = computed(() => Math.max(ESCALA_MAXIMA, this.escalaInicial() * ESCALA_DOBLE_TOQUE));
  private readonly desplazamiento = signal<Punto>({ x: 0, y: 0 });

  protected readonly enInicio = computed(() => {
    const { x, y } = this.desplazamiento();
    return this.escala() === this.escalaInicial() && x === 0 && y === 0;
  });

  protected readonly transformacion = computed(() => {
    const { x, y } = this.desplazamiento();
    return `translate(${x}px, ${y}px) scale(${this.escala()})`;
  });
  // Relativo a la vista inicial: al abrir siempre dice 100%
  protected readonly porcentaje = computed(() => Math.round((this.escala() / this.escalaInicial()) * 100));

  private readonly marco = viewChild.required<ElementRef<HTMLElement>>('marco');
  private readonly imagen = viewChild.required<ElementRef<HTMLImageElement>>('imagen');

  // Punteros apoyados (dedos o mouse) y estado del gesto en curso
  private readonly punteros = new Map<number, Punto>();
  private pellizco: { distancia: number; escala: number } | null = null;

  acercar(): void {
    this.zoomEn(this.escala() + PASO_BOTONES, { x: 0, y: 0 });
  }

  alejar(): void {
    this.zoomEn(this.escala() - PASO_BOTONES, { x: 0, y: 0 });
  }

  restablecer(): void {
    this.escala.set(this.escalaInicial());
    this.desplazamiento.set({ x: 0, y: 0 });
  }

  /** Calcula la vista inicial con los tamaños actuales y vuelve a ella. Corre al cargar la imagen y al girar el celular. */
  @HostListener('window:resize')
  protected ajustar(): void {
    this.escalaInicial.set(this.calcularEscalaInicial());
    this.restablecer();
  }

  private calcularEscalaInicial(): number {
    if (this.ajuste() !== 'alto') return ESCALA_MINIMA;
    const altoMarco = this.marco().nativeElement.clientHeight;
    const altoImagen = this.imagen().nativeElement.offsetHeight;
    if (!altoMarco || !altoImagen) return ESCALA_MINIMA;
    // Una imagen vertical ya llena el alto: queda en 1
    return Math.max(ESCALA_MINIMA, altoMarco / altoImagen);
  }

  protected alApoyar(evento: PointerEvent): void {
    // Con el mouse solo cuenta el botón principal
    if (evento.pointerType === 'mouse' && evento.button !== 0) return;
    (evento.currentTarget as HTMLElement).setPointerCapture?.(evento.pointerId);
    this.punteros.set(evento.pointerId, { x: evento.clientX, y: evento.clientY });
    this.iniciarPellizco();
  }

  protected alMover(evento: PointerEvent): void {
    const anterior = this.punteros.get(evento.pointerId);
    if (!anterior) return;
    evento.preventDefault();
    const actual = { x: evento.clientX, y: evento.clientY };

    if (this.punteros.size >= 2 && this.pellizco) {
      const [otroId] = [...this.punteros.keys()].filter((id) => id !== evento.pointerId);
      const otro = this.punteros.get(otroId)!;
      const centroAntes = medio(anterior, otro);
      this.punteros.set(evento.pointerId, actual);
      const centroAhora = medio(actual, otro);
      const nueva = this.pellizco.escala * (distancia(actual, otro) / this.pellizco.distancia);
      // Acompaña el movimiento de los dos dedos y hace zoom alrededor de su punto medio
      this.mover(centroAhora.x - centroAntes.x, centroAhora.y - centroAntes.y);
      this.zoomEn(nueva, this.relativoAlCentro(centroAhora));
      return;
    }

    this.punteros.set(evento.pointerId, actual);
    if (this.escala() > ESCALA_MINIMA) {
      this.mover(actual.x - anterior.x, actual.y - anterior.y);
    }
  }

  protected alSoltar(evento: PointerEvent): void {
    this.punteros.delete(evento.pointerId);
    this.iniciarPellizco();
  }

  protected alGirarRueda(evento: WheelEvent): void {
    evento.preventDefault();
    const factor = evento.deltaY < 0 ? 1.15 : 1 / 1.15;
    this.zoomEn(this.escala() * factor, this.relativoAlCentro({ x: evento.clientX, y: evento.clientY }));
  }

  protected alDobleToque(evento: MouseEvent): void {
    if (this.escala() !== this.escalaInicial()) {
      this.restablecer();
    } else {
      this.zoomEn(
        this.escalaInicial() * ESCALA_DOBLE_TOQUE,
        this.relativoAlCentro({ x: evento.clientX, y: evento.clientY }),
      );
    }
  }

  private iniciarPellizco(): void {
    if (this.punteros.size < 2) {
      this.pellizco = null;
      return;
    }
    const [a, b] = [...this.punteros.values()];
    this.pellizco = { distancia: Math.max(distancia(a, b), 1), escala: this.escala() };
  }

  /** Cambia la escala dejando quieto el punto `foco` (relativo al centro del marco). */
  private zoomEn(escalaPedida: number, foco: Punto): void {
    const anterior = this.escala();
    const nueva = limitar(escalaPedida, ESCALA_MINIMA, this.maxima());
    if (nueva === anterior) return;
    const { x, y } = this.desplazamiento();
    const razon = nueva / anterior;
    this.escala.set(nueva);
    this.fijarDesplazamiento(foco.x - (foco.x - x) * razon, foco.y - (foco.y - y) * razon);
  }

  private mover(dx: number, dy: number): void {
    const { x, y } = this.desplazamiento();
    this.fijarDesplazamiento(x + dx, y + dy);
  }

  /**
   * No deja ver espacio vacío: se mueve solo lo que la imagen agrandada sobresale del marco.
   * Si en un sentido no sobresale (por ejemplo el alto, con el ajuste al alto), en ese sentido queda centrada.
   */
  private fijarDesplazamiento(x: number, y: number): void {
    const marco = this.marco().nativeElement;
    const imagen = this.imagen().nativeElement;
    const sobraX = Math.max(0, (imagen.offsetWidth * this.escala() - marco.clientWidth) / 2);
    const sobraY = Math.max(0, (imagen.offsetHeight * this.escala() - marco.clientHeight) / 2);
    this.desplazamiento.set({ x: limitar(x, -sobraX, sobraX), y: limitar(y, -sobraY, sobraY) });
  }

  private relativoAlCentro(punto: Punto): Punto {
    const r = this.marco().nativeElement.getBoundingClientRect();
    return { x: punto.x - (r.left + r.width / 2), y: punto.y - (r.top + r.height / 2) };
  }
}
