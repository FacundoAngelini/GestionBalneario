// Consulta del estado real después de volver de Mercado Pago (el webhook puede demorar)
export const INTERVALO_CONSULTA_PAGO_MS = 3000;
export const INTENTOS_MAXIMOS_CONSULTA_PAGO = 20; // ~60 s; después se ofrece "Volver a consultar"

// Vida del link de pago: los mismos plazos que la preferencia, el scheduler y el mail del backend
export const MINUTOS_VIGENCIA_LINK_PAGO = { reserva: 15, pedido: 10 } as const;
