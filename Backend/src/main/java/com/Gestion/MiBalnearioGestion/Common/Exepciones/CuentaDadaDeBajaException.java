package com.Gestion.MiBalnearioGestion.Common.Exepciones;

/**
 * Un cliente dado de baja ingresó con la contraseña correcta. Se lanza solo después de verificar
 * la contraseña, así que no revela nada a quien no tenga las credenciales. El handler la traduce
 * a 403 con el código {@link #CODIGO}, que el login usa para ofrecer la solicitud de reactivación.
 */
public class CuentaDadaDeBajaException extends RuntimeException {

    public static final String CODIGO = "CUENTA_DADA_DE_BAJA";

    public CuentaDadaDeBajaException() {
        super("Tu cuenta está dada de baja. Podés pedir que la reactiven.");
    }
}
