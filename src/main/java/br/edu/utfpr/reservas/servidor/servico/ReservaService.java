package br.edu.utfpr.reservas.servidor.servico;

import static br.edu.utfpr.reservas.comum.Protocolo.QUERY_OK;
import static br.edu.utfpr.reservas.comum.Protocolo.clock;
import static br.edu.utfpr.reservas.comum.Protocolo.timestamp;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.consultar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.executar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.primeiro;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.fail;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.invalid;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.ok;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.resposta;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.manter;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.preenchido;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.validarInicioFuturo;
import static br.edu.utfpr.reservas.servidor.servico.DisponibilidadeService.exigirPeriodoLivre;
import static br.edu.utfpr.reservas.servidor.servico.DisponibilidadeService.validarCapacidade;
import static br.edu.utfpr.reservas.servidor.servico.SalaService.salaAlvo;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.exigirAdmin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Regras de consulta, criacao, alteracao e cancelamento de reservas. */
public final class ReservaService {
    private ReservaService() {}

    public static JsonObject listarReservas(
            Connection c, JsonObject q, String op, Map<String, String> autor) throws SQLException {
        String scope = q.has("scope") ? q.get("scope").getAsString() : "mine";
        if (scope.equals("all")) exigirAdmin(c, q);
        StringBuilder sql =
                new StringBuilder(
                        "SELECT"
                            + " r.reservation_id,r.room_id,s.name,u.user,r.date,r.start_time,r.end_time,r.topic,r.participants"
                            + " FROM reservations r JOIN rooms s ON s.room_id=r.room_id JOIN users"
                            + " u ON u.id=r.user_id WHERE u.deleted=0");
        List<Object> parametros = new ArrayList<>();
        if (!scope.equals("all")) {
            sql.append(" AND r.user_id=?");
            parametros.add(autor.get("id"));
        }
        for (String key : new String[] {"room_id", "date"})
            if (q.has(key)) {
                sql.append(" AND r.").append(key).append("=?");
                parametros.add(q.get(key).getAsString());
            }
        sql.append(" ORDER BY r.date,r.start_time,r.room_id,r.reservation_id");
        JsonArray reservas = new JsonArray();
        for (var reserva : consultar(c, sql.toString(), parametros.toArray())) {
            JsonObject item = new JsonObject();
            for (String key :
                    new String[] {
                        "reservation_id",
                        "room_id",
                        "name",
                        "user",
                        "date",
                        "start_time",
                        "end_time",
                        "topic",
                        "participants"
                    }) item.addProperty(key, reserva.get(key));
            reservas.add(item);
        }
        JsonObject result = ok(op, QUERY_OK);
        result.addProperty("count", Integer.toString(reservas.size()));
        result.add("reservations", reservas);
        return result;
    }

    public static JsonObject criarReserva(
            Connection c, JsonObject q, String op, Map<String, String> autor) throws SQLException {
        var sala = salaAlvo(c, q); // 404 antecede o 400 que depende da capacidade.
        validarCapacidade(sala, q.get("participants").getAsString(), op);
        exigirPeriodoLivre(c, sala, q, "0");
        executar(
                c,
                "INSERT INTO"
                    + " reservations(room_id,user_id,date,start_time,end_time,topic,participants,created_at)"
                    + " VALUES(?,?,?,?,?,?,?,?)",
                sala.get("room_id"),
                autor.get("id"),
                q.get("date").getAsString(),
                q.get("start_time").getAsString(),
                q.get("end_time").getAsString(),
                q.get("topic").getAsString(),
                q.get("participants").getAsString(),
                timestamp());
        JsonObject result = resposta(op, "201", "Reserva realizada com sucesso");
        result.addProperty(
                "reservation_id", primeiro(c, "SELECT last_insert_rowid() AS id").get("id"));
        return result;
    }

    public static Map<String, String> reservaAlvo(Connection c, JsonObject q) throws SQLException {
        var reserva =
                primeiro(
                        c,
                        "SELECT r.*,s.name,u.user FROM reservations r JOIN rooms s ON"
                                + " s.room_id=r.room_id JOIN users u ON u.id=r.user_id WHERE"
                                + " r.reservation_id=?",
                        q.get("reservation_id").getAsString());
        if (reserva == null) fail("404", "Reserva nao encontrada");
        return reserva;
    }

    public static void exigirDono(
            Connection c,
            JsonObject q,
            Map<String, String> reserva,
            Map<String, String> autor,
            boolean permiteAdmin)
            throws SQLException {
        if (!reserva.get("user_id").equals(autor.get("id"))) {
            if (permiteAdmin) exigirAdmin(c, q);
            else fail("403", "Permissao insuficiente");
        }
    }

    public static void exigirReservaAtiva(Map<String, String> reserva) {
        LocalDateTime fim =
                LocalDateTime.parse(reserva.get("date") + "T" + reserva.get("end_time"));
        if (!fim.isAfter(LocalDateTime.now(clock))) fail("409", "Reserva ja encerrada");
    }

    public static JsonObject lerReserva(
            Connection c, JsonObject q, String op, Map<String, String> autor) throws SQLException {
        var reserva = reservaAlvo(c, q);
        exigirDono(c, q, reserva, autor, true);
        JsonObject result = ok(op, QUERY_OK);
        for (String chave :
                new String[] {
                    "reservation_id",
                    "room_id",
                    "name",
                    "user",
                    "date",
                    "start_time",
                    "end_time",
                    "topic",
                    "participants",
                    "created_at"
                }) result.addProperty(chave, reserva.get(chave));
        return result;
    }

    public static JsonObject atualizarReserva(
            Connection c, JsonObject q, String op, Map<String, String> autor) throws SQLException {
        var reserva = reservaAlvo(c, q);
        String salaDestino = manter(q, "room_id", reserva), data = manter(q, "date", reserva);
        var sala = primeiro(c, "SELECT * FROM rooms WHERE room_id=?", salaDestino);
        if (sala == null) fail("404", "Sala nao encontrada");
        exigirDono(c, q, reserva, autor, false);
        exigirReservaAtiva(reserva);
        String inicio = manter(q, "start_time", reserva), fim = manter(q, "end_time", reserva);
        String participantes = manter(q, "participants", reserva);
        validarCapacidade(sala, participantes, op);
        if (inicio.compareTo(fim) >= 0) invalid(op);
        if (preenchido(q, "start_time") || preenchido(q, "date") || preenchido(q, "room_id"))
            validarInicioFuturo(data, inicio, op);
        // 9.3: encurtar uma reserva em andamento e permitido, mas o fim precisa continuar no
        // futuro.
        if (!LocalDateTime.parse(data + "T" + fim).isAfter(LocalDateTime.now(clock))) invalid(op);
        boolean periodoEnviado =
                preenchido(q, "start_time")
                        || preenchido(q, "end_time")
                        || preenchido(q, "room_id")
                        || preenchido(q, "date");
        if (periodoEnviado) {
            JsonObject periodo = new JsonObject();
            periodo.addProperty("date", data);
            periodo.addProperty("start_time", inicio);
            periodo.addProperty("end_time", fim);
            exigirPeriodoLivre(c, sala, periodo, reserva.get("reservation_id"));
        }
        executar(
                c,
                "UPDATE reservations SET"
                        + " room_id=?,date=?,start_time=?,end_time=?,topic=?,participants=? WHERE"
                        + " reservation_id=?",
                sala.get("room_id"),
                data,
                inicio,
                fim,
                manter(q, "topic", reserva),
                participantes,
                reserva.get("reservation_id"));
        return ok(op, "Reserva atualizada com sucesso");
    }

    public static JsonObject cancelarReserva(
            Connection c, JsonObject q, String op, Map<String, String> autor) throws SQLException {
        var reserva = reservaAlvo(c, q);
        exigirDono(c, q, reserva, autor, true);
        exigirReservaAtiva(reserva);
        executar(
                c,
                "DELETE FROM reservations WHERE reservation_id=?",
                reserva.get("reservation_id"));
        return ok(op, "Reserva cancelada com sucesso");
    }
}
