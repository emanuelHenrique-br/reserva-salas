package br.edu.utfpr.reservas.servidor.persistencia;

import static br.edu.utfpr.reservas.comum.JsonProtocolo.JSON_FORMATADO;
import static br.edu.utfpr.reservas.comum.Protocolo.TOKEN_TTL_MS;
import static br.edu.utfpr.reservas.comum.Protocolo.clock;
import static br.edu.utfpr.reservas.comum.Protocolo.timestamp;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.executar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.primeiro;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.string;

import com.google.gson.JsonObject;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;

/** Persiste o resultado das operacoes dentro da mesma transacao do pedido. */
public final class HistoricoRepository {
    private HistoricoRepository() {}

    public static void gravarHistorico(
            Connection c,
            String cliente,
            JsonObject req,
            JsonObject result,
            Map<String, String> actor)
            throws SQLException {
        String op = textoDoCampo(req, "op");
        String status = result.get("status").getAsString();
        Map<String, String> usuario = actor;
        if (usuario == null && req != null) {
            String token = textoDoCampo(req, "token");
            if (token != null && token.matches("[a-f0-9]{64}"))
                usuario =
                        primeiro(
                                c,
                                "SELECT u.id,u.user,u.email FROM sessions s JOIN users u ON"
                                        + " u.id=s.user_id WHERE s.token=? AND s.revoked=0 AND"
                                        + " u.deleted=0 AND s.last_used>?",
                                token,
                                clock.millis() - TOKEN_TTL_MS);
            if (usuario == null
                    && status.startsWith("2")
                    && Set.of("register", "login").contains(op))
                usuario =
                        primeiro(
                                c,
                                "SELECT id,user,email FROM users WHERE email=? AND deleted=0",
                                textoDoCampo(req, "email"));
        }
        executar(
                c,
                "INSERT INTO"
                    + " historico_operacoes(data_hora,cliente,operacao,usuario_id,usuario,email,status,mensagem,dados_enviados,dados_resposta)"
                    + " VALUES(?,?,?,?,?,?,?,?,?,?)",
                timestamp(),
                cliente,
                op == null ? "error" : op,
                usuario == null ? null : usuario.get("id"),
                usuario == null ? textoDoCampo(req, "user") : usuario.get("user"),
                usuario == null ? textoDoCampo(req, "email") : usuario.get("email"),
                status,
                result.get("message").getAsString(),
                dadosParaHistorico(req),
                dadosParaHistorico(result));
    }

    public static String textoDoCampo(JsonObject objeto, String campo) {
        if (objeto == null || !string(objeto.get(campo))) return null;
        return objeto.get(campo).getAsString();
    }

    public static String dadosParaHistorico(JsonObject objeto) {
        return JSON_FORMATADO.toJson(objeto == null ? new JsonObject() : objeto);
    }
}
