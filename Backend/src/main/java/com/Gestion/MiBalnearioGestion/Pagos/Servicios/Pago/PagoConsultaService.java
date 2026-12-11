package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.CierreDiaDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.CobroDelDia;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoADevolverDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoDetalleDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoResumenDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PaginaDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EFiltroEstadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.ETipoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoADevolverMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Specification.PagoSpecification;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Listado paginado y detalle de pagos (C.7). El alcance por rol se aplica acá (AlcancePagos):
 * pedir un tipo que el rol no ve da 403; sin tipo, se fija el único que ve.
 */
@Service
@RequiredArgsConstructor
public class PagoConsultaService {

    static final int TAMANIO_POR_OMISION = 20;
    static final int TAMANIO_MAXIMO = 100;
    private static final Sort ORDEN = Sort.by(Sort.Order.desc("fechaPago"), Sort.Order.desc("id"));

    private final IPagoRepository pagoRepository;
    private final IPagoADevolverRepository pagoADevolverRepository;
    private final PagoADevolverMapper pagoADevolverMapper;
    private final AlcancePagos alcance;

    @Transactional(readOnly = true)
    public PaginaDTO<PagoResumenDTO> listar(ETipoPago tipo, EFiltroEstadoPago estado, MetodoPago metodo,
                                            Double montoMin, Double montoMax,
                                            LocalDate fechaDesde, LocalDate fechaHasta,
                                            Integer pagina, Integer tamanio) {
        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new DatosInvalidoException("La fecha desde no puede ser posterior a la fecha hasta.", "PagoEntity");
        }
        if (montoMin != null && montoMax != null && montoMin > montoMax) {
            throw new DatosInvalidoException("El monto mínimo no puede ser mayor que el máximo.", "PagoEntity");
        }
        ETipoPago tipoEfectivo = tipoSegunAlcance(tipo);

        PredicateSpecification<PagoEntity> basicos = PredicateSpecification.allOf(
                PagoSpecification.metodoPagoIgual(metodo),
                PagoSpecification.montoMayorOIgual(montoMin),
                PagoSpecification.montoMenorOIgual(montoMax),
                PagoSpecification.fechaPagoDesde(fechaDesde),
                PagoSpecification.fechaPagoHasta(fechaHasta));
        Specification<PagoEntity> spec = Specification.allOf(
                Specification.where(basicos),
                PagoSpecification.tipoIgual(tipoEfectivo),
                PagoSpecification.estadoFiltro(estado));

        PageRequest pedido = PageRequest.of(normalizarPagina(pagina), normalizarTamanio(tamanio), ORDEN);
        Page<PagoEntity> page = pagoRepository.findAll(spec, pedido);

        Map<Long, PagoResumenDTO.EstadoDevolucion> devoluciones =
                estadoDevolucionPorPago(page.getContent().stream().map(PagoEntity::getId).toList());
        return PaginaDTO.de(page, p -> resumen(p,
                devoluciones.getOrDefault(p.getId(), PagoResumenDTO.EstadoDevolucion.NINGUNA)));
    }

    /** Cierre del día: cobros de pedidos por medio de pago y por empleado. Sin fecha, hoy. */
    @Transactional(readOnly = true)
    public CierreDiaDTO cierreDelDia(LocalDate fecha) {
        LocalDate dia = fecha == null ? LocalDate.now() : fecha;
        List<CobroDelDia> cobros = pagoRepository.cobrosDePedidosEntre(dia.atStartOfDay(), dia.plusDays(1).atStartOfDay());

        // El pago online no lo cobra nadie: no va en el detalle por empleado
        Map<String, List<CobroDelDia>> porEmpleado = cobros.stream()
                .filter(c -> !c.online())
                .collect(Collectors.groupingBy(c -> String.valueOf(c.empleadoPublicId())));
        List<CierreDiaDTO.Empleado> empleados = porEmpleado.values().stream()
                .map(PagoConsultaService::cierreDeEmpleado)
                .sorted(Comparator.comparingDouble(CierreDiaDTO.Empleado::efectivo).reversed()
                        .thenComparing(CierreDiaDTO.Empleado::nombre))
                .toList();

        return new CierreDiaDTO(dia,
                sumar(cobros, c -> !c.anulado()),
                sumar(cobros, c -> !c.anulado() && c.efectivo()),
                sumar(cobros, c -> !c.anulado() && !c.efectivo() && !c.online()),
                sumar(cobros, c -> !c.anulado() && c.online()),
                contar(cobros, c -> !c.anulado()),
                sumar(cobros, CobroDelDia::anulado),
                contar(cobros, CobroDelDia::anulado),
                empleados);
    }

    private static CierreDiaDTO.Empleado cierreDeEmpleado(List<CobroDelDia> cobros) {
        CobroDelDia uno = cobros.getFirst();
        return new CierreDiaDTO.Empleado(uno.empleadoPublicId(),
                uno.empleadoPublicId() == null ? "Sin empleado" : uno.nombre() + " " + uno.apellido(),
                uno.rol(),
                sumar(cobros, c -> !c.anulado() && c.efectivo()),
                sumar(cobros, c -> !c.anulado() && !c.efectivo()),
                sumar(cobros, CobroDelDia::anulado),
                contar(cobros, c -> !c.anulado()));
    }

    private static double sumar(List<CobroDelDia> cobros, Predicate<CobroDelDia> filtro) {
        return Math.round(cobros.stream().filter(filtro).mapToDouble(CobroDelDia::monto).sum() * 100.0) / 100.0;
    }

    private static int contar(List<CobroDelDia> cobros, Predicate<CobroDelDia> filtro) {
        return (int) cobros.stream().filter(filtro).count();
    }

    @Transactional(readOnly = true)
    public PagoDetalleDTO detalle(UUID publicId) {
        PagoEntity pago = (PagoEntity) Hibernate.unproxy(pagoRepository.findByPublicId(publicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("No existe el pago " + publicId, "PagoEntity")));
        ETipoPago tipo = tipoDe(pago);
        if (tipo == null || !alcance.tiposPermitidos().contains(tipo)) {
            throw new AccessDeniedException("No tiene permisos sobre este pago");
        }
        boolean contacto = alcance.veDatosDeContacto();

        List<PagoADevolverDTO> filas = pagoADevolverRepository.findByPago_IdOrderByFechaRegistroDesc(pago.getId())
                .stream().map(pagoADevolverMapper::convertToDTO)
                .map(d -> contacto ? d : sinContacto(d))
                .toList();

        PagoDetalleDTO.Reserva reserva = null;
        PagoDetalleDTO.Pedido pedido = null;
        ClienteEntity cliente = clienteDe(pago);
        if (pago instanceof PagoReservaEntity pr && pr.getReserva() != null) {
            ReservaEntity r = pr.getReserva();
            reserva = new PagoDetalleDTO.Reserva(r.getPublicId(), r.getEstadoReserva(), r.getFechaInicio(),
                    r.getFechaFin(), r.getMontoTotal(),
                    r.getRecursos() == null ? List.of()
                            : r.getRecursos().stream().map(RecursoEntity::getNombre).toList());
        } else if (pago instanceof PagoPedidoLugarEntity pp && pp.getPedido() != null) {
            PedidoLugarEntity p = pp.getPedido();
            pedido = new PagoDetalleDTO.Pedido(p.getPublicId(), p.getTipoPedido(),
                    p.getPedido() == null ? null : p.getPedido().getNombre(),
                    p.getEstadoPedido(), p.getEstadoCocina(), p.getFechaCreacion());
        }

        return new PagoDetalleDTO(
                resumen(pago, estadoDevolucion(filas)),
                pago.getPaymentIdMp(),
                contacto && cliente != null ? cliente.getEmail() : null,
                reserva,
                pedido,
                filas);
    }

    /** Tipo a filtrar: el pedido si el rol lo ve (403 si no); sin pedido, el único que ve, o todos. */
    ETipoPago tipoSegunAlcance(ETipoPago pedido) {
        Set<ETipoPago> permitidos = alcance.tiposPermitidos();
        if (permitidos.isEmpty()) {
            throw new AccessDeniedException("No tiene permisos para ver pagos");
        }
        if (pedido != null) {
            if (!permitidos.contains(pedido)) {
                throw new AccessDeniedException("No tiene permisos sobre pagos de tipo " + pedido);
            }
            return pedido;
        }
        return permitidos.size() == 1 ? permitidos.iterator().next() : null;
    }

    private Map<Long, PagoResumenDTO.EstadoDevolucion> estadoDevolucionPorPago(List<Long> ids) {
        Map<Long, PagoResumenDTO.EstadoDevolucion> resultado = new HashMap<>();
        if (ids.isEmpty()) {
            return resultado;
        }
        for (Object[] fila : pagoADevolverRepository.contarPorPagoYEstado(ids)) {
            Long pagoId = (Long) fila[0];
            EEstadoDevolucion estado = (EEstadoDevolucion) fila[1];
            // Una sola fila pendiente alcanza para que el pago quede "a devolver"
            if (estado == EEstadoDevolucion.PENDIENTE) {
                resultado.put(pagoId, PagoResumenDTO.EstadoDevolucion.PENDIENTE);
            } else {
                resultado.putIfAbsent(pagoId, PagoResumenDTO.EstadoDevolucion.DEVUELTO);
            }
        }
        return resultado;
    }

    private static PagoResumenDTO.EstadoDevolucion estadoDevolucion(List<PagoADevolverDTO> filas) {
        if (filas.isEmpty()) {
            return PagoResumenDTO.EstadoDevolucion.NINGUNA;
        }
        return filas.stream().anyMatch(f -> f.estado() == EEstadoDevolucion.PENDIENTE)
                ? PagoResumenDTO.EstadoDevolucion.PENDIENTE
                : PagoResumenDTO.EstadoDevolucion.DEVUELTO;
    }

    private PagoResumenDTO resumen(PagoEntity pago, PagoResumenDTO.EstadoDevolucion devolucion) {
        ClienteEntity cliente = clienteDe(pago);
        UUID origen = null;
        String cobradoPor = null;
        if (pago instanceof PagoReservaEntity pr) {
            origen = pr.getReserva() == null ? null : pr.getReserva().getPublicId();
            cobradoPor = pr.getCobradoPor();
        } else if (pago instanceof PagoPedidoLugarEntity pp) {
            origen = pp.getPedido() == null ? null : pp.getPedido().getPublicId();
        }
        return new PagoResumenDTO(
                pago.getPublicId(),
                tipoDe(pago),
                pago.getMonto(),
                pago.getDescuento(),
                pago.getMetodoPago(),
                pago.getEestadoPago(),
                pago.getFechaPago(),
                origen,
                cliente == null ? null : (cliente.getNombre() + " " + cliente.getApellido()).trim(),
                cobradoPor,
                devolucion);
    }

    private static ETipoPago tipoDe(PagoEntity pago) {
        if (pago instanceof PagoReservaEntity) return ETipoPago.RESERVA;
        if (pago instanceof PagoPedidoLugarEntity) return ETipoPago.PEDIDO;
        return null;
    }

    private static ClienteEntity clienteDe(PagoEntity pago) {
        if (pago instanceof PagoReservaEntity pr && pr.getReserva() != null) return pr.getReserva().getCliente();
        if (pago instanceof PagoPedidoLugarEntity pp && pp.getPedido() != null) return pp.getPedido().getCliente();
        return null;
    }

    /** ADMINISTRACION y CAJERO ven el estado de la devolución, sin el email del cliente. */
    private static PagoADevolverDTO sinContacto(PagoADevolverDTO d) {
        return new PagoADevolverDTO(d.publicId(), d.estado(), d.motivo(), d.detalle(), d.monto(), d.moneda(),
                d.metodoPago(), d.paymentIdMp(), d.fechaRegistro(), d.origen(), d.origenPublicId(),
                d.clienteNombre(), null, d.devolucion());
    }

    static int normalizarPagina(Integer pagina) {
        return pagina == null || pagina < 0 ? 0 : pagina;
    }

    static int normalizarTamanio(Integer tamanio) {
        if (tamanio == null || tamanio < 1) return TAMANIO_POR_OMISION;
        return Math.min(tamanio, TAMANIO_MAXIMO);
    }
}
