package br.edu.utfpr.reservas.servidor.servico;

import static br.edu.utfpr.reservas.comum.Protocolo.QUERY_OK;
import static br.edu.utfpr.reservas.comum.Protocolo.TOKEN_TTL_MS;
import static br.edu.utfpr.reservas.comum.Protocolo.clock;
import static br.edu.utfpr.reservas.comum.Protocolo.timestamp;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.consultar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.executar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.primeiro;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.fail;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.ok;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.resposta;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.EMAIL;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.PASSWORD;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.USER;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.campo;
import static br.edu.utfpr.reservas.servidor.seguranca.Seguranca.confere;
import static br.edu.utfpr.reservas.servidor.seguranca.Seguranca.hash;
import static br.edu.utfpr.reservas.servidor.seguranca.Seguranca.tokenAleatorio;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

/** Regras de usuarios, autenticacao e autorizacao. */
public final class UsuarioService {
    private UsuarioService() {}

    public static Map<String, String> autenticar(Connection c, JsonObject q, String op)
            throws SQLException {
        executar(
                c,
                "DELETE FROM admin_tokens WHERE token NOT IN (SELECT token FROM sessions WHERE"
                        + " revoked=0 AND last_used>?)",
                clock.millis() - TOKEN_TTL_MS);
        String token =
                q.get("token").getAsString(); // Formato conferido antes de consultar a sessao.
        var actor =
                primeiro(
                        c,
                        "SELECT u.* FROM sessions s JOIN users u ON u.id=s.user_id WHERE s.token=?"
                                + " AND s.revoked=0 AND u.deleted=0 AND s.last_used>?",
                        token,
                        clock.millis() - TOKEN_TTL_MS);
        if (actor == null) fail("401", "Token invalido ou expirado");
        executar(c, "UPDATE sessions SET last_used=? WHERE token=?", clock.millis(), token);
        return actor;
    }

    public static JsonObject register(Connection c, JsonObject q, String op) throws SQLException {
        String user = campo(q, "user", USER, false, op),
                email = campo(q, "email", EMAIL, false, op),
                password = campo(q, "password", PASSWORD, false, op);
        if (primeiro(c, "SELECT id FROM users WHERE deleted=0 AND (user=? OR email=?)", user, email)
                != null) fail("409", "Usuario ou email ja cadastrado");
        executar(
                c,
                "INSERT INTO users(user,email,password_hash,role,created_at)"
                        + " VALUES(?,?,?,'user',?)",
                user,
                email,
                hash(password),
                timestamp());
        return resposta(op, "201", "Usuario cadastrado com sucesso");
    }

    public static JsonObject login(Connection c, JsonObject q, String op) throws SQLException {
        String email = campo(q, "email", EMAIL, false, op),
                password = campo(q, "password", PASSWORD, false, op);
        var user = primeiro(c, "SELECT * FROM users WHERE email=? AND deleted=0", email);
        if (user == null || !confere(password, user.get("password_hash")))
            fail("401", "Email ou senha incorretos");
        if (primeiro(
                        c,
                        "SELECT token FROM sessions WHERE user_id=? AND revoked=0 AND last_used>?",
                        user.get("id"),
                        clock.millis() - TOKEN_TTL_MS)
                != null) fail("409", "Usuario ja possui sessao ativa");
        executar(
                c,
                "DELETE FROM admin_tokens WHERE token IN (SELECT token FROM sessions WHERE"
                        + " user_id=?)",
                user.get("id"));
        executar(c, "UPDATE sessions SET revoked=1 WHERE user_id=?", user.get("id"));
        String token;
        do {
            token = tokenAleatorio();
        } while (primeiro(c, "SELECT token FROM sessions WHERE token=?", token) != null);
        executar(
                c,
                "INSERT INTO sessions(token,user_id,last_used) VALUES(?,?,?)",
                token,
                user.get("id"),
                clock.millis());
        if ("admin".equals(user.get("role")))
            executar(c, "INSERT INTO admin_tokens(token) VALUES(?)", token);
        JsonObject result = ok(op, "Login realizado com sucesso");
        result.addProperty("token", token);
        result.addProperty("role", user.get("role"));
        return result;
    }

    public static JsonObject updateUser(
            Connection c, JsonObject q, String op, Map<String, String> target) throws SQLException {
        String user = campo(q, "user", USER, true, op),
                password = campo(q, "password", PASSWORD, true, op);
        if (!user.isEmpty()
                && primeiro(
                                c,
                                "SELECT id FROM users WHERE user=? AND id<>? AND deleted=0",
                                user,
                                target.get("id"))
                        != null) fail("409", "Usuario ja esta em uso");
        executar(
                c,
                "UPDATE users SET user=?,password_hash=? WHERE id=?",
                user.isEmpty() ? target.get("user") : user,
                password.isEmpty() ? target.get("password_hash") : hash(password),
                target.get("id"));
        return ok(op, "Dados atualizados com sucesso");
    }

    public static void removerUsuario(Connection c, Map<String, String> user) throws SQLException {
        if ("admin".equals(user.get("role"))
                && primeiro(
                                c,
                                "SELECT id FROM users WHERE role='admin' AND deleted=0 AND id<>?",
                                user.get("id"))
                        == null) fail("403", "Nao e possivel remover o ultimo administrador");
        if (primeiro(c, "SELECT name FROM sqlite_master WHERE type='table' AND name='reservations'")
                != null) executar(c, "DELETE FROM reservations WHERE user_id=?", user.get("id"));
        executar(
                c,
                "DELETE FROM admin_tokens WHERE token IN (SELECT token FROM sessions WHERE"
                        + " user_id=?)",
                user.get("id"));
        executar(c, "DELETE FROM sessions WHERE user_id=?", user.get("id"));
        executar(c, "DELETE FROM users WHERE id=?", user.get("id"));
    }

    public static JsonObject usuarioResposta(String op, Map<String, String> user) {
        JsonObject result = ok(op, QUERY_OK);
        for (String key : new String[] {"user", "email", "role", "created_at"})
            result.addProperty(key, user.get(key));
        return result;
    }

    public static void exigirAdmin(Connection c, JsonObject q) throws SQLException {
        if (primeiro(
                        c,
                        "SELECT token FROM admin_tokens WHERE token=?",
                        q.get("token").getAsString())
                == null) fail("403", "Permissao insuficiente");
    }

    public static Map<String, String> usuarioAlvo(Connection c, JsonObject q) throws SQLException {
        var usuario =
                primeiro(
                        c,
                        "SELECT * FROM users WHERE user=? AND deleted=0",
                        q.get("target_user").getAsString());
        if (usuario == null) fail("404", "Usuario nao encontrado");
        return usuario;
    }

    public static JsonObject listarUsuarios(Connection c, String op) throws SQLException {
        JsonArray usuarios = new JsonArray();
        for (var usuario :
                consultar(c, "SELECT user,email,role FROM users WHERE deleted=0 ORDER BY id")) {
            JsonObject item = new JsonObject();
            for (String key : new String[] {"user", "email", "role"})
                item.addProperty(key, usuario.get(key));
            usuarios.add(item);
        }
        JsonObject result = ok(op, QUERY_OK);
        result.addProperty("count", Integer.toString(usuarios.size()));
        result.add("users", usuarios);
        return result;
    }

    public static JsonObject atualizarUsuarioAdmin(Connection c, JsonObject q, String op)
            throws SQLException {
        var alvo = usuarioAlvo(c, q);
        String role = q.get("role").getAsString();
        if (role.equals("user")
                && "admin".equals(alvo.get("role"))
                && primeiro(
                                c,
                                "SELECT id FROM users WHERE role='admin' AND deleted=0 AND id<>?",
                                alvo.get("id"))
                        == null) fail("403", "Nao e possivel remover o ultimo administrador");
        JsonObject result = updateUser(c, q, op, alvo);
        if (!role.isEmpty()) {
            executar(c, "UPDATE users SET role=? WHERE id=?", role, alvo.get("id"));
            executar(
                    c,
                    "DELETE FROM admin_tokens WHERE token IN (SELECT token FROM sessions WHERE"
                            + " user_id=?)",
                    alvo.get("id"));
            if (role.equals("admin"))
                executar(
                        c,
                        "INSERT INTO admin_tokens(token) SELECT token FROM sessions WHERE user_id=?"
                                + " AND revoked=0 AND last_used>?",
                        alvo.get("id"),
                        clock.millis() - TOKEN_TTL_MS);
        }
        return result;
    }
}
