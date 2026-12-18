package br.edu.utfpr.reservas.servidor.servico;

import static br.edu.utfpr.reservas.comum.JsonProtocolo.JSON;
import static br.edu.utfpr.reservas.comum.Protocolo.QUERY_OK;
import static br.edu.utfpr.reservas.comum.Protocolo.timestamp;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.consultar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.executar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.primeiro;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.fail;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.ok;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.resposta;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.manter;
import static br.edu.utfpr.reservas.servidor.servico.DisponibilidadeService.disponivelNoPeriodo;
import static br.edu.utfpr.reservas.servidor.servico.DisponibilidadeService.slotsDaSala;
import static br.edu.utfpr.reservas.servidor.servico.DisponibilidadeService.temTabelaReservas;

import br.edu.utfpr.reservas.comum.HorariosUtfpr;
import br.edu.utfpr.reservas.comum.JsonProtocolo;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;

/** Regras de cadastro e leitura de salas. */
public final class SalaService {
    private SalaService() {}

    public static Map<String, String> salaAlvo(Connection c, JsonObject q) throws SQLException {
        var sala =
                primeiro(c, "SELECT * FROM rooms WHERE room_id=?", q.get("room_id").getAsString());
        if (sala == null) fail("404", "Sala nao encontrada");
        return sala;
    }

    public static JsonObject salaResposta(JsonObject result, Map<String, String> sala) {
        for (String key : new String[] {"room_id", "name", "capacity", "location", "room_status"})
            result.addProperty(key, sala.get(key));
        result.add("resources", JsonProtocolo.analisarElemento(sala.get("resources")));
        result.add("slots", JsonProtocolo.analisarElemento(sala.get("slots")));
        return result;
    }

    public static JsonObject lerSala(
            Connection c, JsonObject q, String op, Map<String, String> autor) throws SQLException {
        boolean admin =
                q.has("date")
                        && primeiro(
                                        c,
                                        "SELECT token FROM admin_tokens WHERE token=?",
                                        q.get("token").getAsString())
                                != null;
        JsonObject result = ok(op, QUERY_OK);
        if (q.has("date")) result.addProperty("date", q.get("date").getAsString());
        if (q.has("room_id")) {
            var sala = salaAlvo(c, q);
            salaResposta(result, sala);
            if (q.has("date"))
                adicionarAgenda(c, q.get("date").getAsString(), autor, admin, sala, result);
        } else {
            JsonArray salas = new JsonArray();
            for (var sala : consultar(c, "SELECT * FROM rooms ORDER BY room_id")) {
                JsonObject ficha = salaResposta(new JsonObject(), sala);
                if (q.has("date"))
                    adicionarAgenda(c, q.get("date").getAsString(), autor, admin, sala, ficha);
                salas.add(ficha);
            }
            result.addProperty("count", Integer.toString(salas.size()));
            result.add("rooms", salas);
        }
        return result;
    }

    public static void adicionarAgenda(
            Connection c,
            String data,
            Map<String, String> autor,
            boolean admin,
            Map<String, String> sala,
            JsonObject result)
            throws SQLException {
        int dia = HorariosUtfpr.dia(data);
        Set<String> slots = slotsDaSala(sala);
        var reservas =
                consultar(
                        c,
                        "SELECT r.reservation_id,r.user_id,r.start_time,r.end_time,u.user FROM"
                            + " reservations r JOIN users u ON u.id=r.user_id WHERE r.room_id=? AND"
                            + " r.date=? AND u.deleted=0 ORDER BY r.start_time,r.reservation_id",
                        sala.get("room_id"),
                        data);
        JsonArray agenda = new JsonArray();
        for (var aula : HorariosUtfpr.AULAS) {
            String codigo = dia + aula.codigo();
            if (!slots.contains(codigo)) continue;
            Map<String, String> reserva =
                    reservas.stream()
                            .filter(
                                    r ->
                                            r.get("start_time").compareTo(aula.fim()) < 0
                                                    && r.get("end_time").compareTo(aula.inicio())
                                                            > 0)
                            .findFirst()
                            .orElse(null);
            JsonObject horario = new JsonObject();
            horario.addProperty("slot", codigo);
            horario.addProperty("start_time", aula.inicio());
            horario.addProperty("end_time", aula.fim());
            horario.addProperty(
                    "slot_status",
                    reserva == null && sala.get("room_status").equals("active")
                            ? "livre"
                            : "indisponivel");
            if (reserva != null) {
                horario.addProperty("user", reserva.get("user"));
                if (admin || autor.get("id").equals(reserva.get("user_id")))
                    horario.addProperty("reservation_id", reserva.get("reservation_id"));
            }
            agenda.add(horario);
        }
        result.add("agenda", agenda);
    }

    public static JsonObject criarSala(Connection c, JsonObject q, String op) throws SQLException {
        String nome = q.get("name").getAsString();
        if (primeiro(c, "SELECT room_id FROM rooms WHERE name=?", nome) != null)
            fail("409", "Sala ja cadastrada");
        executar(
                c,
                "INSERT INTO rooms(name,capacity,location,resources,room_status,slots)"
                        + " VALUES(?,?,?,?,'active',?)",
                nome,
                q.get("capacity").getAsString(),
                q.get("location").getAsString(),
                JSON.toJson(q.get("resources")),
                JSON.toJson(q.get("slots")));
        JsonObject result = resposta(op, "201", "Sala cadastrada com sucesso");
        result.addProperty("room_id", primeiro(c, "SELECT last_insert_rowid() AS id").get("id"));
        return result;
    }

    public static JsonObject listarSalas(Connection c, JsonObject q, String op)
            throws SQLException {
        JsonArray salas = new JsonArray();
        String capacidade = q.has("min_capacity") ? q.get("min_capacity").getAsString() : "0";
        for (var sala :
                consultar(
                        c, "SELECT * FROM rooms WHERE capacity>=? ORDER BY room_id", capacidade)) {
            JsonObject item = salaResposta(new JsonObject(), sala);
            if (q.has("date"))
                item.addProperty("available", Boolean.toString(disponivelNoPeriodo(c, sala, q)));
            salas.add(item);
        }
        JsonObject result = ok(op, QUERY_OK);
        result.addProperty("count", Integer.toString(salas.size()));
        result.add("rooms", salas);
        return result;
    }

    public static JsonObject atualizarSala(Connection c, JsonObject q, String op)
            throws SQLException {
        var sala = salaAlvo(c, q);
        String nome = manter(q, "name", sala), capacidade = manter(q, "capacity", sala);
        String slots =
                q.has("slots") && ((JsonArray) q.get("slots")).size() > 0
                        ? JSON.toJson(q.get("slots"))
                        : sala.get("slots");
        String recursos = sala.get("resources");
        if (q.has("resources") && ((JsonArray) q.get("resources")).size() > 0) {
            recursos = JSON.toJson(q.get("resources"));
            if (recursos.equals("[\"0\"]")) recursos = "[]";
        }
        if (primeiro(
                        c,
                        "SELECT room_id FROM rooms WHERE name=? AND room_id<>?",
                        nome,
                        sala.get("room_id"))
                != null) fail("409", "Sala ja cadastrada");
        // Preserva a capacidade necessaria para todas as reservas ainda ativas.
        if (Integer.parseInt(capacidade) < Integer.parseInt(sala.get("capacity"))
                && temTabelaReservas(c)
                && primeiro(
                                c,
                                "SELECT reservation_id FROM reservations WHERE room_id=? AND date"
                                        + " || ' ' || end_time || ':00'>? AND CAST(participants AS"
                                        + " INTEGER)>?",
                                sala.get("room_id"),
                                timestamp(),
                                Integer.parseInt(capacidade))
                        != null)
            fail("409", "Capacidade menor que participantes de reservas ativas");
        // Regra 8.7: substituir a grade preserva as reservas existentes.
        executar(
                c,
                "UPDATE rooms SET name=?,capacity=?,location=?,resources=?,room_status=?,slots=?"
                        + " WHERE room_id=?",
                nome,
                capacidade,
                manter(q, "location", sala),
                recursos,
                manter(q, "room_status", sala),
                slots,
                sala.get("room_id"));
        return ok(op, "Sala atualizada com sucesso");
    }

    public static JsonObject removerSala(Connection c, JsonObject q, String op)
            throws SQLException {
        var sala = salaAlvo(c, q);
        if (temTabelaReservas(c)) {
            if (primeiro(
                            c,
                            "SELECT reservation_id FROM reservations WHERE room_id=? AND date || '"
                                    + " ' || end_time || ':00'>?",
                            sala.get("room_id"),
                            timestamp())
                    != null) fail("409", "Sala possui reservas ativas");
            executar(c, "DELETE FROM reservations WHERE room_id=?", sala.get("room_id"));
        }
        executar(c, "DELETE FROM rooms WHERE room_id=?", sala.get("room_id"));
        return ok(op, "Sala removida com sucesso");
    }
}
