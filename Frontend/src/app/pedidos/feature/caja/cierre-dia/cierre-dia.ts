import { Component, computed, inject, signal } from '@angular/core';
import { MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { aIso, desdeIso, hoyIso } from '../../../../core/utils/fechas';
import { formatoPrecio } from '../../../../core/utils/moneda';
import { ETIQUETA_ROL } from '../../../../auth/data-access/auth-model';
import { CobroPedidoService } from '../../../data-access/cobro-pedido-service';
import { CierreDia, CierreEmpleado } from '../../../data-access/pedido-model';

/** Cobros de pedidos de un día: total por medio de pago y lo que tiene que entregar cada empleado. Solo informa. */
@Component({
  selector: 'app-cierre-dia',
  imports: [MatDatepickerModule],
  // Mismo calendario que Pagos y el catálogo
  providers: [provideNativeDateAdapter(), { provide: MAT_DATE_LOCALE, useValue: 'es-AR' }],
  templateUrl: './cierre-dia.html',
  styleUrl: './cierre-dia.css',
})
export class CierreDelDia {
  private readonly cobroApi = inject(CobroPedidoService);

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly fecha = signal(hoyIso());
  protected readonly fechaElegida = computed(() => desdeIso(this.fecha()));
  protected readonly fechaMaxima = desdeIso(hoyIso());
  // En pantallas chicas, el calendario se muestra en un modal (como en el catálogo)
  protected readonly esMovil =
    typeof window !== 'undefined' && window.matchMedia?.('(max-width: 40rem)').matches;
  protected readonly cierre = signal<CierreDia | null>(null);
  protected readonly cargando = signal(false);
  protected readonly error = signal(false);

  constructor() {
    this.cargar();
  }

  protected rol(empleado: CierreEmpleado): string {
    return empleado.rol ? (ETIQUETA_ROL[`ROLE_${empleado.rol}`] ?? '') : '';
  }

  protected elegirFecha(fecha: Date | null): void {
    this.fecha.set(fecha ? aIso(fecha) : hoyIso());
    this.cierre.set(null); // no mostrar los importes de otro día mientras carga
    this.cargar();
  }

  protected cargar(): void {
    const fecha = this.fecha();
    this.cargando.set(true);
    this.error.set(false);
    this.cobroApi.cierreDelDia(fecha).subscribe({
      next: (cierre) => {
        if (fecha !== this.fecha()) return;
        this.cierre.set(cierre);
        this.cargando.set(false);
      },
      error: () => {
        if (fecha !== this.fecha()) return;
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }
}
