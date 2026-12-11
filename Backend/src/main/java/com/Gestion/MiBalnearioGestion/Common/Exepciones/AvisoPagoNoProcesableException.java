package com.Gestion.MiBalnearioGestion.Common.Exepciones;

/**
 * El aviso de pago nunca va a poder procesarse, por más que Mercado Pago lo reintente (id no numérico).
 * El webhook responde 200 solo para esta excepción. Un pago que la API no encuentra (404) no entra acá:
 * puede ser un desfase de Mercado Pago o un token de otra cuenta, y se reintenta.
 */
public class AvisoPagoNoProcesableException extends MercadoPagoException {

    public AvisoPagoNoProcesableException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
