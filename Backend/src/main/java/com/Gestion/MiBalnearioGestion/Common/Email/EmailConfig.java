package com.Gestion.MiBalnearioGestion.Common.Email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Properties;

@Configuration
public class EmailConfig {

    @Value("${spring.mail.host}")
    private String host;

    @Value("${spring.mail.port}")
    private int port;

    @Value("${spring.mail.username}")
    private String username;

    @Value("${spring.mail.password}")
    private String password;

    /** Tiempos máximos en milisegundos: sin ellos, un SMTP que no responde deja trabado un hilo de emailExecutor. */
    @Value("${spring.mail.properties.mail.smtp.connectiontimeout}")
    private int tiempoConexion;

    @Value("${spring.mail.properties.mail.smtp.timeout}")
    private int tiempoLectura;

    @Value("${spring.mail.properties.mail.smtp.writetimeout}")
    private int tiempoEscritura;

    @Bean
    public JavaMailSender javaMailSender() {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(host);
        mailSender.setPort(port);
        mailSender.setUsername(username);
        mailSender.setPassword(password);

        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.smtp.auth", true);
        props.put("mail.smtp.starttls.enable", true);
        props.put("mail.smtp.connectiontimeout", tiempoConexion);
        props.put("mail.smtp.timeout", tiempoLectura);
        props.put("mail.smtp.writetimeout", tiempoEscritura);

        return mailSender;
    }
}