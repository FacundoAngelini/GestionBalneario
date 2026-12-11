package com.Gestion.MiBalnearioGestion.Common.Email;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Los tiempos de application.yaml llegan al JavaMailSender. Carga solo EmailConfig: sin base ni conexión al SMTP. */
class EmailConfigTest {

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(EmailConfig.class)
            .withPropertyValues("MAIL_USERNAME=test", "MAIL_PASSWORD=test", "MAIL_FROM=test@ejemplo.test");

    @Test
    void sinVariablesUsaLosTiemposPorDefecto() {
        contexto.run(c -> assertTiempos(c.getBean(JavaMailSender.class), 5000, 10000, 10000));
    }

    @Test
    void lasVariablesDeEntornoCambianLosTiempos() {
        contexto.withPropertyValues("MAIL_CONNECTION_TIMEOUT_MS=1000", "MAIL_READ_TIMEOUT_MS=2000",
                        "MAIL_WRITE_TIMEOUT_MS=3000")
                .run(c -> assertTiempos(c.getBean(JavaMailSender.class), 1000, 2000, 3000));
    }

    private static void assertTiempos(JavaMailSender sender, int conexion, int lectura, int escritura) {
        Properties props = ((JavaMailSenderImpl) sender).getJavaMailProperties();
        assertEquals(conexion, props.get("mail.smtp.connectiontimeout"));
        assertEquals(lectura, props.get("mail.smtp.timeout"));
        assertEquals(escritura, props.get("mail.smtp.writetimeout"));
    }
}
