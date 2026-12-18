package br.edu.utfpr.reservas.servidor;

import static br.edu.utfpr.reservas.comum.JsonProtocolo.JSON_FORMATADO;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.string;

import br.edu.utfpr.reservas.comum.JsonProtocolo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/** Logs da conexao e eventos locais consumidos pela janela do servidor. */
public final class ConsoleServidor {
    private ConsoleServidor() {}

    public static final PrintStream terminal =
            new PrintStream(System.out, true, StandardCharsets.UTF_8);
    public static final String PREFIXO_LOGADOS = "USUARIOS_LOGADOS ";
    public static final String PREFIXO_CADASTRADOS = "USUARIOS_CADASTRADOS ";
    public static final String PREFIXO_SALAS = "SALAS_SERVIDOR ";
    public static final String PREFIXO_RESERVAS = "RESERVAS_SERVIDOR ";

    public static void exibir(String descricao, JsonObject mensagem) {
        String item =
                mensagem.has("op") && string(mensagem.get("op"))
                        ? letraItemEP3(mensagem.get("op").getAsString())
                        : "";
        terminal.println(
                "\n========================\n"
                        + descricao
                        + (item.isEmpty() ? "" : " • EP3 item " + item + ")")
                        + "\n"
                        + JSON_FORMATADO.toJson(mensagem)
                        + "\n");
    }

    public static String letraItemEP3(String op) {
        if (op.endsWith("_response")) op = op.substring(0, op.length() - "_response".length());
        return switch (op) {
            case "list_rooms", "read_room", "check_availability" -> "j";
            case "list_reservations", "read_reservation" -> "k";
            case "create_reservation" -> "l";
            case "update_reservation" -> "m";
            case "delete_reservation" -> "n";
            default -> "";
        };
    }

    public static void aviso(String evento, String mensagem) {
        if (JSON_FORMATADO == null) {
            terminal.println(
                    "\n========================\n"
                            + evento
                            + "\n{\n  \"event\": "
                            + textoJson(evento)
                            + ",\n  \"message\": "
                            + textoJson(mensagem)
                            + "\n}\n");
            return;
        }
        JsonObject registro = new JsonObject();
        registro.addProperty("event", evento);
        registro.addProperty("message", mensagem);
        exibir(evento, registro);
    }

    public static void registrarMensagem(String cliente, String texto) {
        try {
            exibir(
                    "CLIENTE -> SERVIDOR • Cliente: " + cliente,
                    JsonProtocolo.analisarObjeto(texto));
        } catch (JsonParseException e) {
            JsonObject registro = new JsonObject();
            registro.addProperty("event", "RECEBIDO_INVALIDO");
            registro.addProperty("raw", texto);
            exibir("CLIENTE -> SERVIDOR • Cliente: " + cliente, registro);
        }
    }

    public static String textoJson(String texto) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < texto.length(); i++) {
            char ch = texto.charAt(i);
            if (ch == '"' || ch == '\\') out.append('\\').append(ch);
            else if (ch < 32) out.append(String.format("\\u%04x", (int) ch));
            else out.append(ch);
        }
        return out.append('"').toString();
    }
}
