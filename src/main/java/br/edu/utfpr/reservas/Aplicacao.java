package br.edu.utfpr.reservas;

import br.edu.utfpr.reservas.cliente.ClienteApp;
import br.edu.utfpr.reservas.servidor.ServidorApp;

import java.util.Arrays;

/** Entrada do JAR: seleciona o cliente ou o servidor sem duplicar a inicializacao. */
public final class Aplicacao {
    private Aplicacao() {}

    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Uso: java -jar reserva-salas.jar cliente|servidor [opcoes]");
            return;
        }
        String[] opcoes = Arrays.copyOfRange(args, 1, args.length);
        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "cliente" -> ClienteApp.main(opcoes);
            case "servidor" -> ServidorApp.main(opcoes);
            default -> throw new IllegalArgumentException("Escolha cliente ou servidor.");
        }
    }
}
