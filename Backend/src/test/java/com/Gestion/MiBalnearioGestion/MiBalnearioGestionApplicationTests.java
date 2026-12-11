package com.Gestion.MiBalnearioGestion;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Levanta la aplicación entera sobre H2 en memoria: nunca la MySQL real, Cloudinary ni Mercado Pago.
 * Las propiedades de acá pisan a las variables de entorno, así que aunque estén cargadas (IntelliJ)
 * no se usan. Todos los valores son falsos y solo sirven para que el contexto arranque.
 */
@SpringBootTest(properties = {
        // Base en memoria, con nombre propio y borrada al terminar
        "spring.datasource.url=jdbc:h2:mem:contextloads;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",

        // JwtSecretValidador: más de 32 bytes y fuera de la lista de valores de ejemplo
        "jwt.secret=contextLoads-secreto-solo-para-tests-9f3c1a7e5b2d8046",
        "jwt.expiration=900000",
        "jwt.refresh-expiration=604800000",

        // Servicios externos: valores falsos (crear los clientes no hace llamadas a la red)
        "spring.mail.username=test",
        "spring.mail.password=test",
        "spring.mail.from=test@ejemplo.test",
        "mp.accesstoken=TEST-token-falso",
        "mp.webhook=http://localhost/api/v1/public/webhooks/mercadopago",
        "mp.webhook-secret=clave-falsa-de-test",
        "mp.backurl.success=http://localhost/pago-exitoso",
        "mp.backurl.failure=http://localhost/pago-fallido",
        "mp.backurl.pending=http://localhost/pago-pendiente",
        "cloudinary.cloud-name=test",
        "cloudinary.api-key=test",
        "cloudinary.api-secret=test",

        // DataLoader: contraseñas de las cuentas iniciales, solo para esta base en memoria
        "app.seed.admin-password=Admin-de-test-123",
        "app.seed.gerente-password=Gerente-de-test-123"
})
class MiBalnearioGestionApplicationTests {

    @Test
    void contextLoads() {
    }

}
