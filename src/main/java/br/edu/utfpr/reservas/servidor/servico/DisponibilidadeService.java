package br.edu.utfpr.reservas.servidor.servico;

import static br.edu.utfpr.reservas.comum.Protocolo.QUERY_OK;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.primeiro;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.fail;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.invalid;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.ok;
import static br.edu.utfpr.reservas.servidor.servico.SalaService.salaAlvo;

import br.edu.utfpr.reservas.comum.HorariosUtfpr;
import br.edu.utfpr.reservas.comum.JsonProtocolo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Regras de funcionamento, capacidade e ocupacao. */
public final class DisponibilidadeService {
    private DisponibilidadeService() {}

    public static Set<String> slotsDaSala(Map<String, String> sala) {
        Set<String> slots = new LinkedHashSet<>();
        for (JsonElement item : (JsonArray) JsonProtocolo.analisarElemento(sala.get("slots")))
            slots.add(item.getAsString());
        return slots;
    }

    public static boolean temTabelaReservas(Connection c) throws SQLException {
        return primeiro(
                        c,
                        "SELECT name FROM sqlite_master WHERE type='table' AND name='reservations'")
                != null;
    }

    public static boolean temConflito(Connection c, String sala, JsonObject q) throws SQLException {
        return temTabelaReservas(c)
                && primeiro(
                                c,
                                "SELECT reservation_id FROM reservations WHERE room_id=? AND date=?"
                                        + " AND start_time<? AND end_time>?",
                                sala,
                                q.get("date").getAsString(),
                                q.get("end_time").getAsString(),
                                q.get("start_time").getAsString())
                        != null;
    }

    public static boolean dentroDoFuncionamento(Map<String, String> sala, JsonObject q) {
        int dia = HorariosUtfpr.dia(q.get("date").getAsString());
        Set<String> slots = slotsDaSala(sala);
        return HorariosUtfpr.entre(
                        q.get("start_time").getAsString(), q.get("end_time").getAsString())
                .stream()
                .allMatch(a -> slots.contains(dia + a.codigo()));
    }

    public static boolean disponivelNoPeriodo(Connection c, Map<String, String> sala, JsonObject q)
            throws SQLException {
        return "active".equals(sala.get("room_status"))
                && dentroDoFuncionamento(sala, q)
                && !temConflito(c, sala.get("room_id"), q);
    }

    public static JsonObject consultarDisponibilidade(Connection c, JsonObject q, String op)
            throws SQLException {
        var sala = salaAlvo(c, q);
        JsonObject result = ok(op, QUERY_OK);
        result.addProperty("room_id", sala.get("room_id"));
        for (String chave : new String[] {"date", "start_time", "end_time"})
            result.addProperty(chave, q.get(chave).getAsString());
        result.addProperty("available", Boolean.toString(disponivelNoPeriodo(c, sala, q)));
        return result;
    }

    public static void validarCapacidade(
            Map<String, String> sala, String participantes, String op) {
        if (Integer.parseInt(participantes) > Integer.parseInt(sala.get("capacity"))) invalid(op);
    }

    public static void exigirPeriodoLivre(
            Connection c, Map<String, String> sala, JsonObject periodo, String ignorar)
            throws SQLException {
        if (!"active".equals(sala.get("room_status")))
            fail("409", "Sala indisponivel para reserva");
        if (!dentroDoFuncionamento(sala, periodo))
            fail("409", "Horario fora do funcionamento da sala");
        if (primeiro(
                        c,
                        "SELECT reservation_id FROM reservations WHERE room_id=? AND date=? AND"
                                + " start_time<? AND end_time>? AND reservation_id<>?",
                        sala.get("room_id"),
                        periodo.get("date").getAsString(),
                        periodo.get("end_time").getAsString(),
                        periodo.get("start_time").getAsString(),
                        ignorar)
                != null) fail("409", "Sala ja reservada no periodo solicitado");
    }
}
