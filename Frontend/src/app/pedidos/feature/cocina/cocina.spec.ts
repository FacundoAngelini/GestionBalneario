import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { ErroresPedido } from '../../data-access/errores-pedido';
import { PedidoService } from '../../data-access/pedido-service';
import { Cocina } from './cocina';

describe('Cocina', () => {
  let marcarPreparando: ReturnType<typeof vi.fn>;
  let marcarListo: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    marcarPreparando = vi.fn().mockReturnValue(of({}));
    marcarListo = vi.fn().mockReturnValue(of({}));
    TestBed.configureTestingModule({
      providers: [
        { provide: PedidoService, useValue: { cocina: () => of([]), marcarPreparando, marcarListo } },
        { provide: ErroresPedido, useValue: { mostrar: vi.fn() } },
        { provide: Dialogos, useValue: { confirmar: vi.fn().mockResolvedValue(true) } },
      ],
    });
  });

  it('marca preparando y listo', async () => {
    const cocina = TestBed.createComponent(Cocina).componentInstance as any;
    await cocina.preparando({ publicId: 'p1' });
    await cocina.listo({ publicId: 'p1', ubicacion: 'Mesa 3' });
    expect(marcarPreparando).toHaveBeenCalledWith('p1');
    expect(marcarListo).toHaveBeenCalledWith('p1');
  });

  it('sin estado de cocina se muestra en espera', () => {
    const cocina = TestBed.createComponent(Cocina).componentInstance as any;
    expect(cocina.estado({ estadoCocina: null })).toBe('PENDIENTE');
  });
});
