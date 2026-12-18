package br.edu.utfpr.reservas.cliente;

import static br.edu.utfpr.reservas.comum.JsonProtocolo.JSON_FORMATADO;

import com.google.gson.JsonObject;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/** Mensagens do modo terminal; o painel Swing usa o observador da conexao. */
public final class ConsoleCliente {
    private ConsoleCliente() {}

    public static boolean modoGrafico;
    public static final PrintStream terminal =
            new PrintStream(System.out, true, StandardCharsets.UTF_8);

    public static void exibir(String rotulo, JsonObject mensagem) {
        if (modoGrafico) return;
        titulo(rotulo);
        terminal.println(JSON_FORMATADO.toJson(mensagem));
    }

    public static void aviso(String evento, String mensagem) {
        if (modoGrafico) return;
        terminal.println("\n[" + evento + "] " + mensagem);
    }

    public static void titulo(String texto) {
        terminal.println("\n============================================================");
        terminal.println("  " + texto);
        terminal.println("============================================================");
    }
}
