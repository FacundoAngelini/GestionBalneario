package com.Gestion.MiBalnearioGestion.Common.Exepciones;

/**
 * Mercado Pago rechazó una operación o no respondió. La traduce el handler a 502.
 * Es unchecked a propósito: así la transacción que crea la reserva o el pedido se revierte.
 * El mensaje es para el log; el usuario ve un texto genérico (nunca la respuesta de la API).
 */
public class MercadoPagoException extends RuntimeException {

    public MercadoPagoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
