
import { NgOptimizedImage } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthClient } from '../../../auth/data-access/auth-client';
import { ImagenGaleria } from '../../../galeria/data-access/galeria-model';
import { GaleriaService } from '../../../galeria/data-access/galeria-service';

// Se usa si no hay portada, si falla el pedido o si la imagen de Cloudinary no carga
const PORTADA_REEMPLAZO = {
  url: '/images/hero-playa.webp',
  alt: 'Playa con sombrillas y mar en un día soleado',
};
const ALT_GENERICO = 'Foto del balneario';

@Component({
  selector: 'app-inicio',
  imports: [NgOptimizedImage, RouterLink],
  templateUrl: './inicio.html',
  styleUrl: './inicio.css',
})
export class Inicio {
  private readonly auth = inject(AuthClient);
  private readonly galeriaService = inject(GaleriaService);

  private readonly imagenes = signal<ImagenGaleria[] | null>(null); // null = todavía no cargó
  private readonly portadaFallo = signal(false);

  /** Imagen del hero: null mientras carga (se ve el color de fondo), después la portada o la de reemplazo. */
  protected readonly portada = computed(() => {
    const lista = this.imagenes();
    if (lista === null) return null;
    const imagen = lista.find((i) => i.portada);
    if (!imagen || this.portadaFallo()) return PORTADA_REEMPLAZO;
    return { url: imagen.url, alt: imagen.descripcion || ALT_GENERICO };
  });

  /** Las imágenes de la galería sin la portada, que ya se ve arriba. */
  protected readonly galeria = computed(() => (this.imagenes() ?? []).filter((i) => !i.portada));

  protected readonly altGenerico = ALT_GENERICO;

  protected readonly mostrarReserva = computed(() => {
    // Los visitantes siguen viendo el acceso a reservar.
    if (!this.auth.usuarioLogueado()) return true;

    // Los clientes y el personal autorizado pueden reservar.
    return this.auth.esCliente() || this.auth.esPersonal();
  });

  protected readonly rutaReserva = computed(() => {
    return this.auth.esPersonal()
      ? '/reservas/presencial'
      : '/reservas/mis-reservas';
  });

  protected readonly accesos = [
    {
      titulo: 'Reservá tu lugar',
      texto: 'Carpas, sombrillas y mesas. Elegí fecha y listo.',
      imagen: '/images/carpas.webp',
      alt: 'Fila de carpas frente al mar',
      ruta: '/reservas/mis-reservas',
      cta: 'Reservar',
    },
    {
      titulo: 'Menú del restaurante',
      texto: 'Mirá la carta antes de llegar.',
      imagen: '/images/restaurant.webp',
      alt: 'Mesa servida frente a la playa',
      ruta: '/productos',
      cta: 'Ver menú',
    },
  ];

  constructor() {
    // Página pública: si falla, no se avisa; queda la portada de reemplazo y sin galería
    this.galeriaService.listar().subscribe({
      next: (lista) => this.imagenes.set(lista),
      error: () => this.imagenes.set([]),
    });
  }

  protected alFallarPortada(): void {
    this.portadaFallo.set(true);
  }
}
