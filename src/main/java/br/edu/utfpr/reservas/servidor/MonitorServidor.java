package br.edu.utfpr.reservas.servidor;

import static br.edu.utfpr.reservas.comum.Protocolo.TOKEN_TTL_MS;
import static br.edu.utfpr.reservas.comum.Protocolo.clock;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.PREFIXO_CADASTRADOS;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.PREFIXO_LOGADOS;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.PREFIXO_RESERVAS;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.PREFIXO_SALAS;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.aviso;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.terminal;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.consultar;

import br.edu.utfpr.reservas.servidor.persistencia.BancoDados;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Base64;
import java.util.StringJoiner;

/** Publica cadastros e sessoes para a interface, incluindo a expiracao periodica dos tokens. */
public final class MonitorServidor {
    private final BancoDados banco;

    public MonitorServidor(BancoDados banco) {
        this.banco = banco;
    }

    private String ultimaListaLogados;

    private String ultimaListaCadastros;

    private String ultimaListaSalas;

    private String ultimaListaReservas;

    public synchronized void publicarSessoes() {
        try (Connection c = banco.abrir()) {
            StringJoiner lista = new StringJoiner(";");
            for (var usuario :
                    consultar(
                            c,
                            "SELECT DISTINCT u.user,u.email,u.role FROM sessions s JOIN users u ON"
                                    + " u.id=s.user_id WHERE s.revoked=0 AND s.last_used>? AND"
                                    + " u.deleted=0 ORDER BY u.user",
                            clock.millis() - TOKEN_TTL_MS))
                lista.add(
                        usuario.get("user")
                                + "\t"
                                + usuario.get("email")
                                + "\t"
                                + usuario.get("role"));
            String atual = lista.toString();
            if (!atual.equals(ultimaListaLogados)) {
                terminal.println(PREFIXO_LOGADOS + atual);
                ultimaListaLogados = atual;
            }
            StringJoiner cadastros = new StringJoiner(";");
            for (var usuario :
                    consultar(
                            c,
                            "SELECT user,email,role,created_at FROM users WHERE deleted=0 ORDER BY"
                                    + " user"))
                cadastros.add(
                        usuario.get("user")
                                + "\t"
                                + usuario.get("email")
                                + "\t"
                                + usuario.get("role")
                                + "\t"
                                + usuario.get("created_at"));
            String cadastrosAtuais = cadastros.toString();
            if (!cadastrosAtuais.equals(ultimaListaCadastros)) {
                terminal.println(PREFIXO_CADASTRADOS + cadastrosAtuais);
                ultimaListaCadastros = cadastrosAtuais;
            }
            ultimaListaSalas =
                    publicarTabelaLocal(
                            c,
                            PREFIXO_SALAS,
                            """
                            SELECT room_id,name,capacity,location,
                            CASE room_status WHEN 'active' THEN 'Ativa' ELSE 'Inativa' END AS status,
                            COALESCE((SELECT group_concat(value, ', ') FROM json_each(rooms.resources)), '') AS resources,
                            COALESCE((SELECT group_concat(value, ', ') FROM json_each(rooms.slots)), '') AS slots
                            FROM rooms ORDER BY room_id
                            """,
                            new String[] {
                                "room_id",
                                "name",
                                "capacity",
                                "location",
                                "status",
                                "resources",
                                "slots"
                            },
                            ultimaListaSalas);
            ultimaListaReservas =
                    publicarTabelaLocal(
                            c,
                            PREFIXO_RESERVAS,
                            """
                            SELECT r.reservation_id,r.room_id,s.name,u.user,r.date,r.start_time,r.end_time,r.topic,r.participants
                            FROM reservations r JOIN rooms s ON s.room_id=r.room_id JOIN users u ON u.id=r.user_id
                            WHERE u.deleted=0 ORDER BY r.date,r.start_time,r.reservation_id
                            """,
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
                            },
                            ultimaListaReservas);
        } catch (SQLException e) {
            aviso(
                    "SESSOES_ERRO",
                    "Nao foi possivel atualizar os paineis do servidor: " + e.getMessage());
        }
    }

    public String publicarTabelaLocal(
            Connection c, String prefixo, String sql, String[] colunas, String anterior)
            throws SQLException {
        StringJoiner linhas = new StringJoiner(";");
        for (var registro : consultar(c, sql)) {
            StringJoiner campos = new StringJoiner("\t");
            for (String coluna : colunas)
                campos.add(
                        Base64.getEncoder()
                                .encodeToString(
                                        registro.get(coluna).getBytes(StandardCharsets.UTF_8)));
            linhas.add(campos.toString());
        }
        String atual = linhas.toString();
        if (!atual.equals(anterior)) terminal.println(prefixo + atual);
        return atual;
    }

    public void iniciarMonitorSessoes() {
        publicarSessoes();
        Thread monitor =
                new Thread(
                        () -> {
                            try {
                                while (true) {
                                    Thread.sleep(1000);
                                    publicarSessoes();
                                }
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                        },
                        "monitor-sessoes-ativas");
        monitor.setDaemon(true);
        monitor.start();
    }
}
