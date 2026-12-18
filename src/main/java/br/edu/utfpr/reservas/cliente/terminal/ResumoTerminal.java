package br.edu.utfpr.reservas.cliente.terminal;

import static br.edu.utfpr.reservas.cliente.ConsoleCliente.terminal;
import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.ocultarHorarioLivreIniciado;
import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.texto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Set;

/** Apresentacao textual das salas, agendas e resultados no terminal. */
public final class ResumoTerminal {
    private ResumoTerminal() {}

    private static final String[] DIAS = {
        "", "segunda", "terca", "quarta", "quinta", "sexta", "sabado", "domingo"
    };

    public static void exibirResumo(JsonObject response, JsonObject request) {
        String op = request.get("op").getAsString();
        if (op.equals("read_room") && !response.has("rooms")) resumoSala(response, request);
        if (Set.of("list_rooms", "read_room").contains(op)
                && response.get("rooms") instanceof JsonArray salas)
            for (JsonElement sala : salas)
                if (sala instanceof JsonObject objeto) {
                    JsonObject ficha = objeto.deepCopy();
                    if (response.has("date"))
                        ficha.addProperty("date", response.get("date").getAsString());
                    resumoSala(ficha, request);
                }
    }

    public static String valor(JsonObject objeto, String key) {
        JsonElement valor = objeto.get(key);
        return valor != null && valor.isJsonPrimitive() && valor.getAsJsonPrimitive().isString()
                ? valor.getAsString()
                : "nao informado";
    }

    public static String diaDaData(String data) {
        try {
            return DIAS[java.time.LocalDate.parse(data).getDayOfWeek().getValue()];
        } catch (java.time.format.DateTimeParseException e) {
            return "dia nao informado";
        }
    }

    public static void resumoSala(JsonObject sala, JsonObject request) {
        terminal.println(
                "\nSala "
                        + valor(sala, "room_id")
                        + " - "
                        + valor(sala, "name")
                        + " | Capacidade: "
                        + valor(sala, "capacity"));
        terminal.println("Horarios UTFPR: " + texto(sala, "slots"));
        String status =
                sala.has("available")
                        ? (valor(sala, "available").equals("true") ? "livre" : "indisponivel")
                        : valor(sala, "room_status").equals("active")
                                ? "livre para reservas"
                                : "indisponivel";
        String periodo =
                request.has("start_time")
                        ? valor(request, "date")
                                + " de "
                                + valor(request, "start_time")
                                + " as "
                                + valor(request, "end_time")
                        : "funcionamento da sala";
        terminal.println("Status (" + periodo + "): " + status);
        if (sala.get("agenda") instanceof JsonArray agenda) {
            terminal.println(
                    "Agenda de "
                            + valor(sala, "date")
                            + " ("
                            + diaDaData(valor(sala, "date"))
                            + "):");
            if (agenda.size() == 0) terminal.println("Nenhum horario de funcionamento neste dia.");
            for (JsonElement elemento : agenda)
                if (elemento instanceof JsonObject horario
                        && !ocultarHorarioLivreIniciado(sala, horario))
                    terminal.println(
                            valor(horario, "slot")
                                    + " | "
                                    + valor(horario, "start_time")
                                    + " as "
                                    + valor(horario, "end_time")
                                    + " | "
                                    + valor(horario, "slot_status")
                                    + (horario.has("user")
                                            ? " | Reservado por: " + valor(horario, "user")
                                            : ""));
        }
    }
}
