import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  linkedSignal,
  output,
} from '@angular/core';
import {
  disabled,
  FieldTree,
  form,
  FormField,
  FormRoot,
  maxLength,
  min,
  required,
  TreeValidationResult,
  validate,
} from '@angular/forms/signals';
import { firstValueFrom, Observable } from 'rxjs';
import { mensajeAmigable } from '../../../core/utils/errores';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { CATEGORIAS, formatoPrecio } from '../../data-access/producto-etiquetas';
import { CategoriaProducto, Producto, ProductoRequest } from '../../data-access/producto-model';

export interface ProductoFormModelo {
  nombre: string;
  precio: number | null;
  categoria: CategoriaProducto | '';
  productoDisponible: boolean;
}

const LARGO_MAXIMO_NOMBRE = 100;

const vacio = (): ProductoFormModelo => ({
  nombre: '',
  precio: null,
  categoria: '',
  productoDisponible: true,
});

// Formulario de producto compartido entre la carga y la edición
@Component({
  selector: 'app-producto-form',
  imports: [FormRoot, FormField],
  templateUrl: './producto-form.html',
  styleUrl: './producto-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProductoForm {
  private readonly dialogos = inject(Dialogos);

  /** Datos con los que arranca el formulario; sin datos, vacío. */
  readonly inicial = input<ProductoFormModelo | null>(null);
  /** La casilla solo se muestra al crear: al editar la disponibilidad se cambia con dar de baja y reactivar. */
  readonly conDisponibilidad = input(true);
  readonly textoBoton = input('Guardar producto');
  readonly cancelable = input(false);
  /** Nivel de los títulos de sección, según dónde se use el formulario. */
  readonly nivelTitulos = input<2 | 3>(2);
  /** Llamada al backend que guarda el producto. */
  readonly guardar = input.required<(producto: ProductoRequest) => Observable<Producto>>();

  readonly guardado = output<Producto>();
  readonly cancelado = output<void>();

  protected readonly categorias = CATEGORIAS;
  protected readonly largoMaximoNombre = LARGO_MAXIMO_NOMBRE;

  private readonly modelo = linkedSignal<ProductoFormModelo>(() => this.inicial() ?? vacio());

  // Mismas reglas y mensajes que ProductoDTO en el backend
  protected readonly formulario = form(
    this.modelo,
    (p) => {
      // El backend recorta los espacios de las puntas antes de validar: acá se mide igual
      validate(p.nombre, ({ value }) => {
        const largo = value().trim().length;
        if (largo === 0) return { kind: 'required', message: 'El nombre es obligatorio.' };
        if (largo < 2) return { kind: 'minLength', message: 'El nombre debe tener al menos 2 caracteres.' };
        return undefined;
      });
      maxLength(p.nombre, LARGO_MAXIMO_NOMBRE, { message: 'El nombre no puede superar los 100 caracteres.' });

      required(p.precio, { message: 'El precio es obligatorio.' });
      min(p.precio, 0.01, { message: 'El precio debe ser mayor a 0.' });

      required(p.categoria, { message: 'Seleccioná una categoría.' });

      // Mientras se envía, se bloquean todos los campos
      disabled(p, { when: ({ state }) => state.submitting() });
    },
    {
      submission: {
        action: async (campos) => {
          const m = campos().value();
          const request: ProductoRequest = {
            nombre: m.nombre.trim(),
            precio: Number(m.precio),
            categoria: m.categoria as CategoriaProducto,
            ...(this.conDisponibilidad() ? { productoDisponible: m.productoDisponible } : {}),
          };

          try {
            const producto = await firstValueFrom(this.guardar()(request));
            this.guardado.emit(producto);
            return undefined;
          } catch (error) {
            return this.manejarError(error, campos);
          }
        },
      },
    },
  );

  /** Cómo se va a ver el precio en el menú, con separador de miles. */
  protected readonly precioFormateado = computed(() => {
    const precio = this.modelo().precio;
    return precio !== null && precio > 0 ? formatoPrecio(precio) : null;
  });

  /** Deja el formulario vacío y sin campos tocados, para cargar otro producto. */
  reiniciar(): void {
    this.modelo.set(vacio());
    this.formulario().reset();
  }

  // El nombre repetido va en el campo; el resto, en el diálogo con el mensaje del backend
  private manejarError(error: unknown, campos: FieldTree<ProductoFormModelo>): TreeValidationResult {
    if (error instanceof HttpErrorResponse && error.status === 409) {
      return [{ fieldTree: campos.nombre, kind: 'servidor', message: 'Ya existe un producto con ese nombre.' }];
    }

    const mensaje =
      error instanceof HttpErrorResponse
        ? mensajeAmigable(error, 'No se pudo guardar el producto. Intentá nuevamente.')
        : 'Ocurrió un error inesperado. Intentá de nuevo';
    void this.dialogos.avisar('error', 'No se pudo guardar el producto', mensaje);
    return undefined;
  }
}
