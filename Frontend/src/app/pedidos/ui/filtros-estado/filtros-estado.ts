import { Component, input, model } from '@angular/core';

export interface OpcionFiltro<T extends string> {
  valor: T;
  etiqueta: string;
  cantidad: number;
}

/** Filtros con contador: <app-filtros-estado [opciones]="filtros()" [(valor)]="filtro" etiqueta="Filtrar pedidos" /> */
@Component({
  selector: 'app-filtros-estado',
  template: `
    <div class="filtros" role="group" [attr.aria-label]="etiqueta()">
      @for (o of opciones(); track o.valor) {
        <button type="button" class="btn filtro" [class.filtro--activo]="valor() === o.valor"
                [attr.aria-pressed]="valor() === o.valor" (click)="valor.set(o.valor)">
          {{ o.etiqueta }} <span class="filtro__cantidad">{{ o.cantidad }}</span>
        </button>
      }
    </div>
  `,
  styleUrl: './filtros-estado.css',
})
export class FiltrosEstado<T extends string> {
  readonly opciones = input.required<OpcionFiltro<T>[]>();
  readonly valor = model.required<T>();
  readonly etiqueta = input('Filtrar por estado');
}
