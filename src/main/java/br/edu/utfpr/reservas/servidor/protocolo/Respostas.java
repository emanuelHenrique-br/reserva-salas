package br.edu.utfpr.reservas.servidor.protocolo;

import com.google.gson.JsonObject;

/** Fabrica das respostas e erros padronizados enviados pelo servidor. */
public final class Respostas {
    private Respostas() {}

    public static JsonObject ok(String op, String message) {
        return resposta(op, "200", message);
    }

    public static void fail(String status, String message) {
        throw new ErroProtocolo(status, message);
    }

    public static void invalid(String op) {
        String message =
                switch (op) {
                    case "register" -> "Dados de cadastro em formato invalido";
                    case "login" -> "Email ou senha em formato invalido";
                    case "logout", "read_user" -> "Token em formato invalido";
                    case "admin_list_users" -> "Token em formato invalido";
                    case "delete_user" -> "Senha em formato invalido";
                    case "create_room", "update_room" -> "Dados da sala em formato invalido";
                    case "create_reservation", "update_reservation" ->
                            "Dados da reserva em formato invalido";
                    case "list_rooms", "list_reservations" -> "Filtros em formato invalido";
                    default -> "Dados em formato invalido";
                };
        fail("400", message);
    }

    public static JsonObject resposta(String op, String status, String message) {
        JsonObject result = new JsonObject();
        result.addProperty("op", op.equals("error") ? op : op + "_response");
        result.addProperty("status", status);
        result.addProperty("message", message);
        return result;
    }
}
