import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { CobroPedidoService } from '../../../data-access/cobro-pedido-service';
import { CierreDia } from '../../../data-access/pedido-model';
import { CierreDelDia } from './cierre-dia';

const CIERRE: CierreDia = {
  fecha: '2026-12-10',
  total: 9000,
  efectivo: 5000,
  posnet: 3000,
  online: 1000,
  cobros: 4,
  anulado: 700,
  cobrosAnulados: 1,
  empleados: [
    { empleadoPublicId: 'e1', nombre: 'Ana Ruiz', rol: 'REPARTIDOR', efectivo: 5000, posnet: 3000, anulado: 700, cobros: 3 },
  ],
};

describe('CierreDelDia', () => {
  const cierreDelDia = vi.fn();

  beforeEach(() => {
    cierreDelDia.mockReset().mockReturnValue(of(CIERRE));
    TestBed.configureTestingModule({ providers: [{ provide: CobroPedidoService, useValue: { cierreDelDia } }] });
  });

  const crear = () => {
    const fixture = TestBed.createComponent(CierreDelDia);
    fixture.detectChanges();
    const texto = () => (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');
    return { fixture, texto, c: fixture.componentInstance as any };
  };

  it('muestra los totales, los anulados aparte y lo que entrega cada uno', () => {
    const t = crear().texto();
    for (const esperado of ['9.000', '5.000', '3.000', '1.000', '1 cobro anulado', '700', 'Ana Ruiz', 'Repartidor']) {
      expect(t).toContain(esperado);
    }
  });

  it('al cambiar de día no deja a la vista el anterior ni acepta su respuesta tardía', () => {
    const { c } = crear();
    const tardia = new Subject<CierreDia>();
    cierreDelDia.mockReturnValueOnce(tardia);
    c.elegirFecha(new Date(2026, 11, 8));
    expect(c.cierre()).toBeNull();
    const otro = { ...CIERRE, fecha: '2026-12-09' };
    cierreDelDia.mockReturnValueOnce(of(otro));
    c.elegirFecha(new Date(2026, 11, 9));
    tardia.next(CIERRE);
    expect(c.cierre()).toBe(otro);
    expect(cierreDelDia).toHaveBeenLastCalledWith('2026-12-09');
  });

  it('avisa si falla', () => {
    cierreDelDia.mockReturnValue(throwError(() => new Error()));
    expect(crear().texto()).toContain('No se pudo cargar el cierre');
  });
});
