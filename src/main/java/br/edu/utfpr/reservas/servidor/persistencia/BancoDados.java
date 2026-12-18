package br.edu.utfpr.reservas.servidor.persistencia;

import static br.edu.utfpr.reservas.comum.JsonProtocolo.JSON;
import static br.edu.utfpr.reservas.comum.Protocolo.TOKEN_TTL_MS;
import static br.edu.utfpr.reservas.comum.Protocolo.clock;
import static br.edu.utfpr.reservas.comum.Protocolo.timestamp;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.aviso;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.consultar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.executar;
import static br.edu.utfpr.reservas.servidor.persistencia.Sql.primeiro;
import static br.edu.utfpr.reservas.servidor.seguranca.Seguranca.hash;

import br.edu.utfpr.reservas.comum.HorariosUtfpr;

import com.google.gson.JsonArray;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;

/** Configura conexoes, cria o esquema e migra bancos existentes sem perder os cadastros. */
public final class BancoDados {
    private static final String SQL_HISTORICO_VISUAL =
            """
            CREATE VIEW IF NOT EXISTS historico_visual AS
            SELECT
                id AS "Nº",
                COALESCE(strftime('%d/%m/%Y %H:%M:%S', data_hora), data_hora) AS "Data e hora",
                CASE operacao
                    WHEN 'register' THEN 'Cadastro'
                    WHEN 'read_user' THEN 'Consulta'
                    WHEN 'login' THEN 'Login'
                    WHEN 'update_user' THEN 'Atualização'
                    WHEN 'logout' THEN 'Logout'
                    WHEN 'delete_user' THEN 'Exclusão'
                    WHEN 'admin_list_users' THEN 'Listagem de usuários (ADM)'
                    WHEN 'admin_read_user' THEN 'Consulta de usuário (ADM)'
                    WHEN 'admin_update_user' THEN 'Atualização de usuário (ADM)'
                    WHEN 'admin_delete_user' THEN 'Exclusão de usuário (ADM)'
                    WHEN 'create_room' THEN 'Cadastro de sala'
                    WHEN 'list_rooms' THEN 'Listagem de salas'
                    WHEN 'read_room' THEN 'Consulta de sala'
                    WHEN 'update_room' THEN 'Atualização de sala'
                    WHEN 'delete_room' THEN 'Exclusão de sala'
                    WHEN 'list_reservations' THEN 'Consulta da agenda de reservas'
                    WHEN 'check_availability' THEN 'Consulta de disponibilidade'
                    WHEN 'create_reservation' THEN 'Criacao de reserva'
                    WHEN 'read_reservation' THEN 'Consulta de reserva'
                    WHEN 'update_reservation' THEN 'Atualizacao de reserva'
                    WHEN 'delete_reservation' THEN 'Cancelamento de reserva'
                    WHEN 'error' THEN 'Requisição inválida'
                    ELSE operacao
                END AS "Operação",
                COALESCE(NULLIF(usuario, ''), 'Não identificado') AS "Usuário",
                COALESCE(NULLIF(email, ''), '—') AS "E-mail",
                CASE substr(status, 1, 1)
                    WHEN '2' THEN 'Sucesso (' || status || ')'
                    WHEN '4' THEN 'Rejeitada (' || status || ')'
                    WHEN '5' THEN 'Erro (' || status || ')'
                    ELSE status
                END AS "Resultado",
                mensagem AS "Mensagem",
                ltrim(cliente, '/') AS "Cliente"
            FROM historico_operacoes
            ORDER BY id DESC
            """;

    private static final String SQL_USUARIOS_CADASTRADOS =
            """
            CREATE VIEW IF NOT EXISTS usuarios_cadastrados AS
            SELECT
                id AS "ID",
                user AS "Usuário",
                email AS "E-mail",
                CASE role
                    WHEN 'admin' THEN 'Administrador'
                    ELSE 'Usuário comum'
                END AS "Perfil",
                COALESCE(strftime('%d/%m/%Y %H:%M:%S', created_at), created_at) AS "Data do cadastro"
            FROM users
            WHERE deleted = 0
            ORDER BY id
            """;

    private static final String SQL_SALAS_CADASTRADAS =
            """
            CREATE VIEW IF NOT EXISTS salas_cadastradas AS
            SELECT
                room_id AS "ID",
                name AS "Sala",
                capacity AS "Capacidade",
                location AS "Localização",
                CASE room_status
                    WHEN 'active' THEN 'Livre para reservas'
                    ELSE 'Indisponível'
                END AS "Situação",
                COALESCE((SELECT group_concat(value, ', ') FROM json_each(rooms.resources)), '—') AS "Recursos",
                COALESCE((SELECT group_concat(value, ', ') FROM json_each(rooms.slots)), '—') AS "Horários (UTFPR)"
            FROM rooms
            ORDER BY room_id
            """;
    private final String url;

    public BancoDados(String arquivo) {
        this.url = "jdbc:sqlite:" + arquivo;
    }

    public String arquivo() {
        return url.substring("jdbc:sqlite:".length());
    }

    public void iniciarBanco() throws SQLException {

        try (Connection c = abrir();
                Statement s = c.createStatement()) {
            s.execute("PRAGMA journal_mode=WAL");
            s.execute(
                    "CREATE TABLE IF NOT EXISTS users (id INTEGER PRIMARY KEY AUTOINCREMENT, user"
                        + " TEXT NOT NULL, email TEXT NOT NULL, password_hash TEXT NOT NULL, role"
                        + " TEXT NOT NULL CHECK(role IN ('user','admin')), created_at TEXT NOT"
                        + " NULL, deleted INTEGER NOT NULL DEFAULT 0)");
            s.execute(
                    "CREATE UNIQUE INDEX IF NOT EXISTS users_name_active ON users(user) WHERE"
                            + " deleted=0");
            s.execute(
                    "CREATE UNIQUE INDEX IF NOT EXISTS users_email_active ON users(email) WHERE"
                            + " deleted=0");
            s.execute(
                    "CREATE TABLE IF NOT EXISTS sessions (token TEXT PRIMARY KEY, user_id INTEGER"
                            + " NOT NULL REFERENCES users(id), last_used INTEGER NOT NULL, revoked"
                            + " INTEGER NOT NULL DEFAULT 0)");
            s.execute("CREATE INDEX IF NOT EXISTS sessions_user ON sessions(user_id)");
            s.execute(
                    "CREATE TABLE IF NOT EXISTS admin_tokens (token TEXT PRIMARY KEY REFERENCES"
                            + " sessions(token) ON DELETE CASCADE)");
            s.execute(
                    "CREATE TABLE IF NOT EXISTS rooms (room_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + " name TEXT NOT NULL UNIQUE, capacity INTEGER NOT NULL CHECK(capacity"
                        + " BETWEEN 1 AND 9999), location TEXT NOT NULL, resources TEXT NOT NULL,"
                        + " room_status TEXT NOT NULL CHECK(room_status IN"
                        + " ('active','inactive')))");
            // Migracao preserva as salas e cadastros das versoes anteriores.
            adicionarColunaSala(c, "weekdays", "TEXT NOT NULL DEFAULT '1,2,3,4,5,6,7'");
            adicionarColunaSala(c, "open_time", "TEXT NOT NULL DEFAULT '00:00'");
            adicionarColunaSala(c, "close_time", "TEXT NOT NULL DEFAULT '23:59'");
            adicionarColunaSala(c, "slots", "TEXT");
            s.execute(
                    "CREATE TABLE IF NOT EXISTS reservations (reservation_id INTEGER PRIMARY KEY"
                        + " AUTOINCREMENT, room_id INTEGER NOT NULL REFERENCES rooms(room_id),"
                        + " user_id INTEGER NOT NULL REFERENCES users(id), date TEXT NOT NULL,"
                        + " start_time TEXT NOT NULL, end_time TEXT NOT NULL, topic TEXT NOT NULL,"
                        + " participants INTEGER NOT NULL CHECK(participants BETWEEN 1 AND 9999),"
                        + " created_at TEXT NOT NULL)");
            s.execute(
                    "CREATE INDEX IF NOT EXISTS reservations_room_period ON"
                            + " reservations(room_id,date,start_time,end_time)");
            s.execute("CREATE INDEX IF NOT EXISTS reservations_user ON reservations(user_id)");
            s.execute(
                    "CREATE TABLE IF NOT EXISTS historico_operacoes (id INTEGER PRIMARY KEY"
                        + " AUTOINCREMENT, data_hora TEXT NOT NULL, cliente TEXT NOT NULL, operacao"
                        + " TEXT NOT NULL, usuario_id INTEGER, usuario TEXT, email TEXT, status"
                        + " TEXT NOT NULL, mensagem TEXT NOT NULL, dados_enviados TEXT NOT NULL,"
                        + " dados_resposta TEXT NOT NULL)");
            s.execute(
                    "CREATE INDEX IF NOT EXISTS historico_usuario ON"
                            + " historico_operacoes(usuario_id,id)");
            s.execute("DROP VIEW IF EXISTS historico_visual");
            s.execute(SQL_HISTORICO_VISUAL);
            s.execute(SQL_USUARIOS_CADASTRADOS);
            s.execute(SQL_SALAS_CADASTRADAS);
            c.setAutoCommit(false);
            try {
                migrarHorariosSalas(c);
                if (primeiro(c, "SELECT id FROM users WHERE role='admin' AND deleted=0") == null) {
                    if (primeiro(
                                    c,
                                    "SELECT id FROM users WHERE deleted=0 AND (user='admin' OR"
                                            + " email='admin@admin.com')")
                            != null)
                        aviso(
                                "ADMIN_INICIAL",
                                "Conflito com user admin ou email admin@admin.com. Corrija o banco"
                                        + " para criar o administrador inicial (protocolo 3.15).");
                    else {
                        executar(
                                c,
                                "INSERT INTO users(user,email,password_hash,role,created_at)"
                                        + " VALUES('admin','admin@admin.com',?,'admin',?)",
                                hash("admin"),
                                timestamp());
                        aviso(
                                "ADMIN_INICIAL",
                                "Conta inicial criada: admin@admin.com / senha admin (protocolo"
                                        + " 3.15).");
                    }
                }
                executar(c, "DELETE FROM admin_tokens");
                executar(
                        c,
                        "INSERT INTO admin_tokens(token) SELECT s.token FROM sessions s JOIN users"
                                + " u ON u.id=s.user_id WHERE u.role='admin' AND u.deleted=0 AND"
                                + " s.revoked=0 AND s.last_used>?",
                        clock.millis() - TOKEN_TTL_MS);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public void migrarHorariosSalas(Connection c) throws SQLException {
        for (var sala : consultar(c, "SELECT * FROM rooms WHERE slots IS NULL OR slots=''")) {
            JsonArray slots = new JsonArray();
            List<String> dias = Arrays.asList(sala.get("weekdays").split(","));
            for (int dia = 1; dia <= 6; dia++)
                if (dias.contains(Integer.toString(dia)))
                    for (var aula :
                            HorariosUtfpr.entre(sala.get("open_time"), sala.get("close_time")))
                        slots.add((dia + 1) + aula.codigo());
            String status = sala.get("room_status");
            if (slots.size() == 0) {
                // Sem equivalencia na tabela nova: manter indisponivel para revisao, sem perder a
                // sala nem reservas.
                slots.add("2M1");
                status = "inactive";
                aviso(
                        "REVISAR_HORARIOS",
                        "Sala "
                                + sala.get("room_id")
                                + " sem horarios antigos compativeis com a UTFPR. Mantida"
                                + " indisponivel; revise sua grade antes de ativa-la.");
            }
            executar(
                    c,
                    "UPDATE rooms SET slots=?,room_status=? WHERE room_id=?",
                    JSON.toJson(slots),
                    status,
                    sala.get("room_id"));
        }
    }

    public void adicionarColunaSala(Connection c, String coluna, String definicao)
            throws SQLException {
        for (var campo : consultar(c, "PRAGMA table_info(rooms)"))
            if (coluna.equals(campo.get("name"))) return;
        try (Statement statement = c.createStatement()) {
            statement.execute("ALTER TABLE rooms ADD COLUMN " + coluna + " " + definicao);
        }
    }

    public Connection abrir() throws SQLException {
        Connection c = DriverManager.getConnection(url);
        if (c == null) throw new SQLException("URL SQLite invalida: " + url);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys=ON");
            s.execute("PRAGMA busy_timeout=5000");
        }
        return c;
    }
}
