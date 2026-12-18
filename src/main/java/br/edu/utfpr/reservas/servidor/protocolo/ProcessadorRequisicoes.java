package br.edu.utfpr.reservas.servidor.protocolo;

import static br.edu.utfpr.reservas.comum.Protocolo.OPERACOES;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.aviso;
import static br.edu.utfpr.reservas.servidor.persistencia.HistoricoRepository.gravarHistorico;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.executar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.primeiro;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.fail;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.ok;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.resposta;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.PASSWORD;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.campo;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.preenchido;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.string;
import static br.edu.utfpr.reservas.servidor.protocolo.ValidadorRequisicoes.validarCampos;
import static br.edu.utfpr.reservas.servidor.seguranca.Seguranca.confere;
import static br.edu.utfpr.reservas.servidor.servico.DisponibilidadeService.consultarDisponibilidade;
import static br.edu.utfpr.reservas.servidor.servico.ReservaService.atualizarReserva;
import static br.edu.utfpr.reservas.servidor.servico.ReservaService.cancelarReserva;
import static br.edu.utfpr.reservas.servidor.servico.ReservaService.criarReserva;
import static br.edu.utfpr.reservas.servidor.servico.ReservaService.lerReserva;
import static br.edu.utfpr.reservas.servidor.servico.ReservaService.listarReservas;
import static br.edu.utfpr.reservas.servidor.servico.SalaService.atualizarSala;
import static br.edu.utfpr.reservas.servidor.servico.SalaService.criarSala;
import static br.edu.utfpr.reservas.servidor.servico.SalaService.lerSala;
import static br.edu.utfpr.reservas.servidor.servico.SalaService.listarSalas;
import static br.edu.utfpr.reservas.servidor.servico.SalaService.removerSala;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.atualizarUsuarioAdmin;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.autenticar;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.exigirAdmin;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.listarUsuarios;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.login;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.register;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.removerUsuario;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.updateUser;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.usuarioAlvo;
import static br.edu.utfpr.reservas.servidor.servico.UsuarioService.usuarioResposta;

import br.edu.utfpr.reservas.comum.TransporteJson;
import br.edu.utfpr.reservas.servidor.MonitorServidor;
import br.edu.utfpr.reservas.servidor.persistencia.BancoDados;

import com.google.gson.JsonObject;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Coordena validacao, transacao, locks e despacho; cada servidor possui seu proprio processador.
 */
public final class ProcessadorRequisicoes {
    private final BancoDados banco;
    private final MonitorServidor monitor;

    public ProcessadorRequisicoes(BancoDados banco, MonitorServidor monitor) {
        this.banco = banco;
        this.monitor = monitor;
    }

    private final Map<Long, Object> locksSalas = new java.util.concurrent.ConcurrentHashMap<>();

    public Object lockDaSala(String id) {
        return locksSalas.computeIfAbsent(Long.parseLong(id), chave -> new Object());
    }

    public synchronized JsonObject processar(JsonObject req, String cliente) {
        if (!req.has("op") || !string(req.get("op")))
            return respostaComHistorico(
                    cliente, req, resposta("error", "400", "Requisicao invalida"));
        String op = req.get("op").getAsString();
        if (!OPERACOES.contains(op))
            return respostaComHistorico(
                    cliente, req, resposta("error", "400", "Operacao desconhecida"));
        try {
            validarCampos(req, op);
            try (Connection c = banco.abrir()) {
                c.setAutoCommit(false);
                try {
                    Map<String, String> actor = null;
                    if (!op.equals("register") && !op.equals("login"))
                        actor = autenticar(c, req, op);
                    Savepoint beforeOperation = c.setSavepoint();
                    JsonObject result;
                    try {
                        result = executarOperacao(c, op, req, actor);
                    } catch (ErroProtocolo e) {
                        if (actor == null) throw e;
                        c.rollback(beforeOperation);
                        result = resposta(op, e.status, e.getMessage());
                    } catch (SQLException | RuntimeException e) {
                        // Desfaz a operacao, preservando a renovacao do token ativo (regra 3.3).
                        c.rollback(beforeOperation);
                        aviso(
                                "ERRO",
                                "Falha interna em " + op + ": " + e.getClass().getSimpleName());
                        result = resposta(op, "500", "Erro interno do servidor");
                    }
                    try {
                        TransporteJson.serializarResposta(result);
                    } catch (IOException e) {
                        throw new ErroProtocolo("500", "Erro interno do servidor");
                    }
                    gravarHistorico(c, cliente, req, result, actor);
                    c.commit();
                    avisarHistoricoSalvo();
                    return result;
                } catch (SQLException | RuntimeException e) {
                    c.rollback();
                    throw e;
                }
            }
        } catch (ErroProtocolo e) {
            return respostaComHistorico(cliente, req, resposta(op, e.status, e.getMessage()));
        } catch (SQLException | RuntimeException e) {
            aviso("ERRO", "Falha interna em " + op + ": " + e.getClass().getSimpleName());
            return respostaComHistorico(
                    cliente, req, resposta(op, "500", "Erro interno do servidor"));
        }
    }

    public JsonObject respostaComHistorico(String cliente, JsonObject req, JsonObject result) {
        try (Connection c = banco.abrir()) {
            gravarHistorico(c, cliente, req, result, null);
            avisarHistoricoSalvo();
        } catch (SQLException | RuntimeException e) {
            aviso("HISTORICO_ERRO", "Nao foi possivel gravar o historico: " + e.getMessage());
        }
        return result;
    }

    public void avisarHistoricoSalvo() {
        aviso(
                "HISTORICO_SALVO",
                "Operacao registrada no banco. Abra historico_visual para consultar de forma"
                        + " organizada.");
        monitor.publicarSessoes();
    }

    public JsonObject executarOperacao(Connection c, String op, JsonObject q, Map<String, String> a)
            throws SQLException {
        SortedSet<Long> salas = new TreeSet<>();
        if (Set.of("create_reservation", "update_room", "delete_room").contains(op))
            salas.add(Long.parseLong(q.get("room_id").getAsString()));
        else if (Set.of("update_reservation", "delete_reservation").contains(op)) {
            var reserva =
                    primeiro(
                            c,
                            "SELECT room_id FROM reservations WHERE reservation_id=?",
                            q.get("reservation_id").getAsString());
            if (reserva != null) salas.add(Long.parseLong(reserva.get("room_id")));
            if (op.equals("update_reservation") && preenchido(q, "room_id"))
                salas.add(Long.parseLong(q.get("room_id").getAsString()));
        }
        return executarComLocks(c, op, q, a, new ArrayList<>(salas), 0);
    }

    public JsonObject executarComLocks(
            Connection c,
            String op,
            JsonObject q,
            Map<String, String> a,
            List<Long> salas,
            int indice)
            throws SQLException {
        if (indice == salas.size()) return executarSobLock(c, op, q, a);
        // 5.6: origem e destino em ordem numerica crescente, sem adquirir duas vezes o mesmo lock.
        // processar mantem a secao critica da transacao ate o commit.
        synchronized (lockDaSala(Long.toString(salas.get(indice)))) {
            return executarComLocks(c, op, q, a, salas, indice + 1);
        }
    }

    public JsonObject executarSobLock(Connection c, String op, JsonObject q, Map<String, String> a)
            throws SQLException {
        // Entrega 2: a autorizacao usa a whitelist do servidor, nunca o role enviado pelo cliente.
        if (op.startsWith("admin_")
                || Set.of("create_room", "update_room", "delete_room").contains(op))
            exigirAdmin(c, q);
        return switch (op) {
            // g) Receber e realizar cadastro de usuário comum (C).
            case "register" -> register(c, q, op);
            // h) Enviar os dados do cadastro de usuário comum (R).
            case "read_user" -> usuarioResposta(op, a);
            // i) Receber e tratar pedido de login do cliente.
            case "login" -> login(c, q, op);
            // j) Receber e tratar pedido de logout do cliente.
            case "logout" -> {
                executar(c, "DELETE FROM admin_tokens WHERE token=?", q.get("token").getAsString());
                executar(
                        c,
                        "UPDATE sessions SET revoked=1 WHERE token=?",
                        q.get("token").getAsString());
                yield ok(op, "Logout realizado com sucesso");
            }
            // k) Atualizar dados do cadastro – usuário comum (U).
            case "update_user" -> updateUser(c, q, op, a);
            // l) Apagar dados do cadastro – usuário comum (D).
            case "delete_user" -> {
                String password = campo(q, "password", PASSWORD, false, op);
                if (!confere(password, a.get("password_hash"))) fail("403", "Senha incorreta");
                removerUsuario(c, a);
                yield ok(op, "Usuario removido com sucesso");
            }
            // Entrega 2: administracao dos cadastros, preservando as operacoes do proprio usuario.
            case "admin_list_users" -> listarUsuarios(c, op);
            case "admin_read_user" -> usuarioResposta(op, usuarioAlvo(c, q));
            case "admin_update_user" -> atualizarUsuarioAdmin(c, q, op);
            case "admin_delete_user" -> {
                removerUsuario(c, usuarioAlvo(c, q));
                yield ok(op, "Usuario removido com sucesso");
            }
            // Entrega 2: cadastro, consulta, atualizacao e remocao de salas.
            case "create_room" -> criarSala(c, q, op);
            case "list_rooms" -> listarSalas(c, q, op);
            case "read_room" -> lerSala(c, q, op, a);
            case "update_room" -> atualizarSala(c, q, op);
            case "delete_room" -> removerSala(c, q, op);
            case "list_reservations" -> listarReservas(c, q, op, a);
            case "check_availability" -> consultarDisponibilidade(c, q, op);
            case "create_reservation" -> criarReserva(c, q, op, a);
            case "read_reservation" -> lerReserva(c, q, op, a);
            case "update_reservation" -> atualizarReserva(c, q, op, a);
            case "delete_reservation" -> cancelarReserva(c, q, op, a);
            default -> throw new IllegalStateException(op);
        };
    }
}
