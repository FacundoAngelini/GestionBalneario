package com.Gestion.MiBalnearioGestion.Common.Handlers;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.ReservaPresencialDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoLugarDTO;
import com.Gestion.MiBalnearioGestion.Recursos.DTO.RecursoLoteDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.CancelarReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import jakarta.validation.Valid;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Datos que antes llegaban vacíos al servicio y daban 400 solo porque fallaba el código (NullPointerException).
 * Ahora se rechazan al validar el cuerpo, con un mensaje que dice qué falta y sin llegar al servicio.
 */
class ValidacionDatosIncompletosTest {

    private static final String UUID_VALIDO = "123e4567-e89b-12d3-a456-426614174000";

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Controlador())
            .setControllerAdvice(new GlobalExcepcionHandler()).build();

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "/cancelar   | {'clientePublicId':'UUID','fechaInicio':'2026-12-20','fechaFin':'2026-12-20'} | Falta indicar la reserva a cancelar",
            "/reserva    | {'recursosPublicIds':[null]}                     | Hay un recurso sin identificar",
            "/presencial | {'recursosPublicIds':['UUID',null],'cobrarAhora':false} | Hay un recurso sin identificar",
            "/pedido     | {'pedidos':[null]}                               | Hay un producto sin datos",
            "/pedido     | {'pedidos':[{'productoId':'UUID'}]}              | Falta la cantidad",
            "/pedido     | {'pedidos':[{'productoId':'UUID','cantidad':0}]} | La cantidad debe ser 1 o más",
            "/pedido     | {'pedidos':[{'cantidad':1}]}                     | Falta indicar el producto",
            "/lote       | {'precios':[null]}                               | Hay un precio sin datos"})
    void elDatoQueFaltaDa400ConUnMensajeClaro(String ruta, String json, String mensaje) throws Exception {
        MockHttpServletResponse respuesta = enviar(ruta, json);
        String cuerpo = respuesta.getContentAsString(StandardCharsets.UTF_8);

        assertEquals(400, respuesta.getStatus());
        assertTrue(cuerpo.contains(mensaje), cuerpo);
        assertEquals(cuerpo.indexOf(mensaje), cuerpo.lastIndexOf(mensaje), "el mensaje no sale repetido: " + cuerpo);
        assertFalse(cuerpo.contains("idError"), "no es un error inesperado");
    }

    @Test
    void losDatosCompletosPasan() throws Exception {
        assertEquals(200, enviar("/cancelar",
                "{'publicId':'UUID','clientePublicId':'UUID','fechaInicio':'2026-12-20','fechaFin':'2026-12-20'}").getStatus());
        assertEquals(200, enviar("/pedido",
                "{'tipoPedido':'CARPA','recursoPublicId':'UUID','pedidos':[{'productoId':'UUID','cantidad':2}]}").getStatus());
        assertEquals(200, enviar("/presencial",
                "{'clientePublicId':'UUID','fechaInicio':'2026-12-20','fechaFin':'2026-12-20','modalidad':'DIA','cobrarAhora':false,'recursosPublicIds':['UUID']}").getStatus());
    }

    private MockHttpServletResponse enviar(String ruta, String json) throws Exception {
        return mvc.perform(post(ruta).contentType(MediaType.APPLICATION_JSON)
                .content(json.replace("UUID", UUID_VALIDO).replace('\'', '"'))).andReturn().getResponse();
    }

    @RestController
    static class Controlador {
        @PostMapping("/cancelar")
        void cancelar(@Valid @RequestBody CancelarReservaDTO dto) {
        }

        @PostMapping("/reserva")
        void reserva(@Valid @RequestBody ReservaDTO dto) {
        }

        @PostMapping("/presencial")
        void presencial(@Valid @RequestBody ReservaPresencialDTO dto) {
        }

        @PostMapping("/pedido")
        void pedido(@Valid @RequestBody PedidoLugarDTO dto) {
        }

        @PostMapping("/lote")
        void lote(@Valid @RequestBody RecursoLoteDTO dto) {
        }
    }
}
