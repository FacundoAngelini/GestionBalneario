package com.Gestion.MiBalnearioGestion.Pedidos.Controller;

import com.Gestion.MiBalnearioGestion.Auth.Security.SecurityService;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.CobroMesaRequest;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.DetallePedidoRequest;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoLugarDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IDetallePedidoService;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IPedidoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Los @PreAuthorize de PedidoController: qué rol puede llamar a cada endpoint.
 *
 * Levanta un contexto de Spring mínimo, sin base de datos ni filtro JWT: solo el controller,
 * la seguridad por método (@EnableMethodSecurity) y servicios falsos. Se llama al método del
 * controller directamente; si el rol no alcanza, Spring lanza AccessDeniedException, que la API
 * devuelve como 403 (GlobalExcepcionHandler). El código HTTP en sí no se prueba acá.
 */
@SpringJUnitConfig(PedidoControllerSeguridadTest.Config.class)
class PedidoControllerSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean IPedidoService pedidoService() { return mock(IPedidoService.class); }
        @Bean IDetallePedidoService detallePedidoService() { return mock(IDetallePedidoService.class); }
        // Los @PreAuthorize lo llaman por nombre (@securityService); un falso responde "no es el dueño"
        @Bean(name = "securityService") SecurityService securityService() { return mock(SecurityService.class); }
        @Bean PedidoController pedidoController(IPedidoService p, IDetallePedidoService d) {
            return new PedidoController(p, d);
        }
    }

    @Autowired private PedidoController controller;
    @Autowired private IPedidoService pedidoService;
    @Autowired private IDetallePedidoService detallePedidoService;
    @Autowired private SecurityService securityService;

    private static final UUID ID = UUID.randomUUID();

    @BeforeEach
    void limpiarFalsos() {
        reset(pedidoService, detallePedidoService, securityService); // cada test arranca sin llamadas registradas
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    /** Endpoints de pedidos reservados al personal, cada uno con su nombre para el reporte. */
    static Stream<Arguments> endpointsDelPersonal() {
        return Stream.of(
                Arguments.of("GET /pedidos", (Consumer<PedidoController>) c -> c.buscarTodos(null, null, null)),
                Arguments.of("GET /pedidos/cocina", (Consumer<PedidoController>) PedidoController::listarCocina),
                Arguments.of("GET /pedidos/entregados", (Consumer<PedidoController>) PedidoController::listarEntregadosDeHoy),
                Arguments.of("GET /pedidos/reparto", (Consumer<PedidoController>) PedidoController::listarReparto),
                Arguments.of("PATCH /entregado", (Consumer<PedidoController>) c -> c.entregado(ID)),
                Arguments.of("GET /pedidos/mesa/{n}", (Consumer<PedidoController>) c -> c.cuentaDeMesa(1)),
                Arguments.of("PATCH /cerrar-cuenta", (Consumer<PedidoController>) c -> c.cerrarCuenta(ID)),
                Arguments.of("PATCH /reabrir-cuenta", (Consumer<PedidoController>) c -> c.reabrirCuenta(ID)),
                Arguments.of("GET /pedidos/mesa/{n}/historial", (Consumer<PedidoController>) c -> c.historialDeMesa(1, null)),
                Arguments.of("POST /cobrar-mesa", (Consumer<PedidoController>) c -> c.cobrarMesa(ID, new CobroMesaRequest(MetodoPago.EFECTIVO))),
                Arguments.of("POST /cobrar-posnet", (Consumer<PedidoController>) c -> c.cobrarPosnet(ID)),
                Arguments.of("GET /ticket", (Consumer<PedidoController>) c -> c.ticketDePedido(ID)));
    }

    @ParameterizedTest(name = "cliente en {0}: 403")
    @MethodSource("endpointsDelPersonal")
    void clienteNoPuedeUsarLosEndpointsDePedidosDelPersonal(String endpoint, Consumer<PedidoController> llamada) {
        // Prepara: usuario CLIENTE
        loguearComo("ROLE_CLIENTE");
        assertThrows(AccessDeniedException.class, () -> llamada.accept(controller));
        // Verifica: la llamada no llegó al servicio
        verifyNoInteractions(pedidoService);
    }

    @Test
    void clienteNoPuedeVerNiCancelarUnPedidoAjeno() {
        // Prepara: usuario CLIENTE; el chequeo de dueño (falso) responde que el pedido no es suyo
        loguearComo("ROLE_CLIENTE");
        when(securityService.esDuenioDelPedido(ID)).thenReturn(false);
        // Ejecuta y verifica: ver el pedido y cancelarlo lanzan "acceso denegado" (403)
        assertThrows(AccessDeniedException.class, () -> controller.buscarPorId(ID));
        assertThrows(AccessDeniedException.class, () -> controller.cancelarPedido(ID));
        // Verifica: nada llegó al servicio
        verifyNoInteractions(pedidoService);
    }

    @ParameterizedTest(name = "{0} no puede cancelar un pedido")
    @ValueSource(strings = {"ROLE_REPARTIDOR", "ROLE_COCINERO", "ROLE_ADMINISTRACION"})
    void repartidorCocineroYAdministracionNoCancelanPedidos(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, () -> controller.cancelarPedido(ID));
        verifyNoInteractions(pedidoService);
    }

    @ParameterizedTest(name = "{0} puede cancelar un pedido sin pagar")
    @ValueSource(strings = {"ROLE_MOZO", "ROLE_CAJERO", "ROLE_GERENTE", "ROLE_ADMIN"})
    void mozoCajeroGerenteYAdminCancelanPedidosSinPagar(String rol) {
        loguearComo(rol);
        assertDoesNotThrow(() -> controller.cancelarPedido(ID));
        // Verifica: llegó al servicio (que después controla el lugar del pedido)
        verify(pedidoService).cancelarPedido(ID);
    }

    @Test
    void clienteCancelaSuPropioPedido() {
        loguearComo("ROLE_CLIENTE");
        when(securityService.esDuenioDelPedido(ID)).thenReturn(true);
        assertDoesNotThrow(() -> controller.cancelarPedido(ID));
        verify(pedidoService).cancelarPedido(ID);
    }

    @ParameterizedTest(name = "{0} puede usar cobrar-efectivo")
    @ValueSource(strings = {"ROLE_MOZO", "ROLE_CAJERO", "ROLE_REPARTIDOR", "ROLE_GERENTE", "ROLE_ADMIN"})
    void mozoCajeroRepartidorGerenteYAdminPuedenUsarCobrarEfectivo(String rol) {
        // Prepara: cada uno de los 5 roles (5 corridas)
        loguearComo(rol);
        // Ejecuta: llama a cobrar-efectivo, sin "acceso denegado"
        assertDoesNotThrow(() -> controller.cobrarEfectivo(ID));
        // Verifica: pasó la seguridad y llegó al servicio (que después controla el lugar del pedido)
        verify(pedidoService).cobrarEfectivo(ID);
    }

    @ParameterizedTest(name = "{0} cobra con posnet y ve los entregados")
    @ValueSource(strings = {"ROLE_MOZO", "ROLE_CAJERO", "ROLE_REPARTIDOR", "ROLE_GERENTE", "ROLE_ADMIN"})
    void quienesCobranUsanElPosnetYVenLosEntregados(String rol) {
        loguearComo(rol);
        assertDoesNotThrow(() -> controller.cobrarPosnet(ID));
        assertDoesNotThrow(() -> controller.listarEntregadosDeHoy());
        verify(pedidoService).cobrarPosnet(ID);
        verify(pedidoService).listarEntregadosDeHoy();
    }

    @Test
    void cocineroNoCobraNiVeLosEntregados() {
        loguearComo("ROLE_COCINERO");
        assertThrows(AccessDeniedException.class, () -> controller.cobrarPosnet(ID));
        assertThrows(AccessDeniedException.class, () -> controller.listarEntregadosDeHoy());
        verifyNoInteractions(pedidoService);
    }

    @Test
    void clienteNoPuedeCobrarEnEfectivo() {
        // Prepara: usuario CLIENTE
        loguearComo("ROLE_CLIENTE");
        // Ejecuta y verifica: cobrar-efectivo lanza "acceso denegado" (403)
        assertThrows(AccessDeniedException.class, () -> controller.cobrarEfectivo(ID));
        // Verifica: no se cobró nada
        verifyNoInteractions(pedidoService);
    }

    // ---------- 6C.6: pedido para llevar y productos de una mesa ----------

    @Test
    void repartidorNoPuedeCrearPedidosParaLlevar() {
        // Prepara: usuario REPARTIDOR (solo reparte y cobra)
        loguearComo("ROLE_REPARTIDOR");
        // Ejecuta y verifica: cargar un pedido para llevar lanza "acceso denegado" (403)
        assertThrows(AccessDeniedException.class, () -> controller.crearPedidoLugarPresencial(new PedidoLugarDTO()));
        // Verifica: no se creó ningún pedido
        verifyNoInteractions(pedidoService);
    }

    @ParameterizedTest(name = "{0} puede cargar un pedido para llevar")
    @ValueSource(strings = {"ROLE_CAJERO", "ROLE_GERENTE", "ROLE_ADMIN"})
    void cajeroGerenteYAdminCreanPedidosParaLlevar(String rol) {
        // Prepara: cada uno de los 3 roles (3 corridas)
        loguearComo(rol);
        PedidoLugarDTO dto = new PedidoLugarDTO();
        // Ejecuta: carga el pedido, sin "acceso denegado"
        assertDoesNotThrow(() -> controller.crearPedidoLugarPresencial(dto));
        // Verifica: pasó la seguridad y llegó al servicio
        verify(pedidoService).crearPedidoLugarPresencial(dto);
    }

    @ParameterizedTest(name = "{0} agrega y quita productos")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE", "ROLE_MOZO", "ROLE_CAJERO"})
    void adminGerenteMozoYCajeroAgreganYQuitanProductos(String rol) {
        // Prepara: cada uno de los 4 roles (4 corridas) y un producto para agregar
        loguearComo(rol);
        DetallePedidoRequest producto = new DetallePedidoRequest(1, UUID.randomUUID());
        // Ejecuta: agrega un producto y quita otro, sin "acceso denegado"
        assertDoesNotThrow(() -> controller.agregarDetalle(ID, producto));
        assertDoesNotThrow(() -> controller.eliminarDetalle(ID));
        // Verifica: las dos llamadas llegaron a sus servicios
        verify(pedidoService).agregarDetalleAMesa(ID, producto);
        verify(detallePedidoService).eliminarDetalle(ID);
    }

    @Test
    void clienteNoPuedeAgregarNiQuitarProductosAunqueSeaElDuenio() {
        // Prepara: usuario CLIENTE y el chequeo de dueño (falso) responde que el pedido SÍ es suyo.
        // Antes del 6C.6 eso le abría "agregar"; ahora agregar y quitar no miran quién es el dueño.
        loguearComo("ROLE_CLIENTE");
        lenient().when(securityService.esDuenioDelPedido(ID)).thenReturn(true);
        // Ejecuta y verifica: agregar y quitar lanzan "acceso denegado" (403)
        assertThrows(AccessDeniedException.class,
                () -> controller.agregarDetalle(ID, new DetallePedidoRequest(1, UUID.randomUUID())));
        assertThrows(AccessDeniedException.class, () -> controller.eliminarDetalle(ID));
        // Verifica: nada llegó a los servicios
        verifyNoInteractions(pedidoService, detallePedidoService);
    }

    @ParameterizedTest(name = "{0} no agrega ni quita productos")
    @ValueSource(strings = {"ROLE_REPARTIDOR", "ROLE_COCINERO", "ROLE_ADMINISTRACION"})
    void repartidorCocineroYAdministracionNoAgreganNiQuitanProductos(String rol) {
        // Prepara: cada uno de los 3 roles (3 corridas)
        loguearComo(rol);
        // Ejecuta y verifica: agregar y quitar lanzan "acceso denegado" (403)
        assertThrows(AccessDeniedException.class,
                () -> controller.agregarDetalle(ID, new DetallePedidoRequest(1, UUID.randomUUID())));
        assertThrows(AccessDeniedException.class, () -> controller.eliminarDetalle(ID));
        // Verifica: nada llegó a los servicios
        verifyNoInteractions(pedidoService, detallePedidoService);
    }

    // ---------- F.6-B: mis pedidos y pedido online del cliente ----------

    @Test
    void clienteVeSusPedidos() {
        // Prepara: usuario CLIENTE
        loguearComo("ROLE_CLIENTE");
        // Ejecuta y verifica: GET /pedidos/mios pasa la seguridad y llega al servicio
        assertDoesNotThrow(() -> controller.misPedidos());
        verify(pedidoService).listarDelCliente();
    }

    @ParameterizedTest(name = "{0} no usa GET /pedidos/mios")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE", "ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_COCINERO"})
    void personalNoUsaMisPedidos(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, () -> controller.misPedidos());
        verifyNoInteractions(pedidoService);
    }

    @Test
    void clienteCreaUnPedidoOnlineASuNombre() {
        // Prepara: CLIENTE y el chequeo (falso) responde que el clienteId es el suyo
        loguearComo("ROLE_CLIENTE");
        PedidoLugarDTO dto = dtoOnline(UUID.randomUUID());
        when(securityService.esElPropioCliente(dto.getClienteId())).thenReturn(true);
        // Ejecuta y verifica: llega al servicio
        assertDoesNotThrow(() -> controller.crearPedidoLugarOnline(dto));
        verify(pedidoService).crearPedidoLugarOnline(dto);
    }

    @Test
    void clienteNoCreaUnPedidoOnlineANombreDeOtro() {
        // Prepara: CLIENTE con un clienteId ajeno
        loguearComo("ROLE_CLIENTE");
        PedidoLugarDTO dto = dtoOnline(UUID.randomUUID());
        when(securityService.esElPropioCliente(dto.getClienteId())).thenReturn(false);
        // Ejecuta y verifica: 403 y nada llega al servicio
        assertThrows(AccessDeniedException.class, () -> controller.crearPedidoLugarOnline(dto));
        verifyNoInteractions(pedidoService);
    }

    @Test
    void clienteSinClienteIdNoCreaUnPedidoOnline() {
        // Prepara: CLIENTE sin clienteId en el body
        loguearComo("ROLE_CLIENTE");
        // Ejecuta y verifica: 403 sin consultar el dueño ni llegar al servicio
        assertThrows(AccessDeniedException.class, () -> controller.crearPedidoLugarOnline(dtoOnline(null)));
        verify(securityService, never()).esElPropioCliente(any());
        verifyNoInteractions(pedidoService);
    }

    @ParameterizedTest(name = "{0} carga un pedido online para un cliente")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE"})
    void adminYGerenteCreanPedidosOnline(String rol) {
        loguearComo(rol);
        PedidoLugarDTO dto = dtoOnline(UUID.randomUUID());
        assertDoesNotThrow(() -> controller.crearPedidoLugarOnline(dto));
        verify(pedidoService).crearPedidoLugarOnline(dto);
    }

    @ParameterizedTest(name = "{0} no carga pedidos online")
    @ValueSource(strings = {"ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_COCINERO"})
    void elRestoDelPersonalNoCreaPedidosOnline(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, () -> controller.crearPedidoLugarOnline(dtoOnline(UUID.randomUUID())));
        verifyNoInteractions(pedidoService);
    }

    private static PedidoLugarDTO dtoOnline(UUID clienteId) {
        PedidoLugarDTO dto = new PedidoLugarDTO();
        dto.setClienteId(clienteId);
        dto.setRecursoPublicId(UUID.randomUUID());
        return dto;
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        List.of(new SimpleGrantedAuthority(rol))));
    }
}
