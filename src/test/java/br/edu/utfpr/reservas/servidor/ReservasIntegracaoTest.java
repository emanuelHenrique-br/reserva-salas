package br.edu.utfpr.reservas.servidor;

import static org.junit.jupiter.api.Assertions.*;

import br.edu.utfpr.reservas.comum.HorariosUtfpr;
import br.edu.utfpr.reservas.comum.Protocolo;
import br.edu.utfpr.reservas.servidor.persistencia.BancoDados;
import br.edu.utfpr.reservas.servidor.protocolo.ProcessadorRequisicoes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

class ReservasIntegracaoTest {
    @TempDir Path pasta;
    private BancoDados banco;
    private ProcessadorRequisicoes processador;
    private String admin, dono, terceiro, sala, destino, dia;

    private JsonObject enviar(String status, String op, String... campos) {
        JsonObject q = new JsonObject();
        q.addProperty("op", op);
        for (int i = 0; i < campos.length; i += 2) q.addProperty(campos[i], campos[i + 1]);
        JsonObject r = processador.processar(q, "teste-local");
        assertEquals(status, r.get("status").getAsString(), r::toString);
        return r;
    }

    private String login(String email, String senha) {
        return enviar("200", "login", "email", email, "password", senha).get("token").getAsString();
    }

    private String criarSala(String nome) {
        JsonObject q = new JsonObject();
        for (var e :
                Map.of(
                                "op",
                                "create_room",
                                "token",
                                admin,
                                "name",
                                nome,
                                "capacity",
                                "20",
                                "location",
                                "Bloco A")
                        .entrySet()) q.addProperty(e.getKey(), e.getValue());
        q.add("resources", new JsonArray());
        JsonArray slots = new JsonArray();
        for (int d = 2; d <= 7; d++)
            for (var aula : HorariosUtfpr.AULAS) slots.add(d + aula.codigo());
        q.add("slots", slots);
        JsonObject r = processador.processar(q, "teste-local");
        assertEquals("201", r.get("status").getAsString(), r::toString);
        return r.get("room_id").getAsString();
    }

    private String reservar() {
        return enviar(
                        "201",
                        "create_reservation",
                        "token",
                        dono,
                        "room_id",
                        sala,
                        "date",
                        dia,
                        "start_time",
                        "13:00",
                        "end_time",
                        "13:50",
                        "topic",
                        "Estudos",
                        "participants",
                        "3")
                .get("reservation_id")
                .getAsString();
    }

    private String disponibilidade(String room) {
        return enviar(
                        "200",
                        "check_availability",
                        "token",
                        dono,
                        "room_id",
                        room,
                        "date",
                        dia,
                        "start_time",
                        "13:00",
                        "end_time",
                        "13:50")
                .get("available")
                .getAsString();
    }

    @BeforeEach
    void prepararBancoIsolado() throws Exception {
        banco = new BancoDados(pasta.resolve("teste.db").toString());
        banco.iniciarBanco();
        processador = new ProcessadorRequisicoes(banco, new MonitorServidor(banco));
        admin = login("admin@admin.com", "admin");
        for (String name : new String[] {"aluno", "colega"})
            enviar(
                    "201",
                    "register",
                    "user",
                    name,
                    "email",
                    name + "@teste.com",
                    "password",
                    "teste123");
        dono = login("aluno@teste.com", "teste123");
        terceiro = login("colega@teste.com", "teste123");
        sala = criarSala("Sala Estudos");
        destino = criarSala("Sala Jogos");
        LocalDate data = LocalDate.now(Protocolo.ZONA).plusDays(10);
        while (data.getDayOfWeek().getValue() == 7) data = data.plusDays(1);
        dia = data.toString();
    }

    @Test
    void trocarDeSalaLiberaOrigemECancelarLiberaDestino() {
        String id = reservar();
        assertEquals("false", disponibilidade(sala));
        enviar(
                "200",
                "update_reservation",
                "token",
                dono,
                "reservation_id",
                id,
                "room_id",
                destino,
                "start_time",
                "",
                "end_time",
                "",
                "topic",
                "Projeto",
                "participants",
                "4");
        assertEquals("true", disponibilidade(sala));
        assertEquals("false", disponibilidade(destino));
        var lida = enviar("200", "read_reservation", "token", dono, "reservation_id", id);
        assertEquals(destino, lida.get("room_id").getAsString());
        assertEquals("Projeto", lida.get("topic").getAsString());
        enviar("200", "delete_reservation", "token", dono, "reservation_id", id);
        assertEquals("true", disponibilidade(destino));
    }

    @Test
    void vintePedidosSimultaneosGeramUmaUnicaReserva() throws Exception {
        var pool = Executors.newFixedThreadPool(20);
        var inicio = new CountDownLatch(1);
        try {
            var pedidos = new ArrayList<java.util.concurrent.Future<String>>();
            for (int i = 0; i < 20; i++) {
                String roomId = i % 2 == 0 ? sala : "0".repeat(10 - sala.length()) + sala;
                pedidos.add(
                        pool.submit(
                                () -> {
                                    assertTrue(inicio.await(10, TimeUnit.SECONDS));
                                    JsonObject q = new JsonObject();
                                    for (var e :
                                            Map.of(
                                                            "op",
                                                            "create_reservation",
                                                            "token",
                                                            dono,
                                                            "room_id",
                                                            roomId,
                                                            "date",
                                                            dia,
                                                            "start_time",
                                                            "13:00",
                                                            "end_time",
                                                            "13:50",
                                                            "topic",
                                                            "Concorrencia",
                                                            "participants",
                                                            "3")
                                                    .entrySet())
                                        q.addProperty(e.getKey(), e.getValue());
                                    return processador
                                            .processar(q, "concorrente")
                                            .get("status")
                                            .getAsString();
                                }));
            }
            inicio.countDown();
            var resultados = new ArrayList<String>();
            for (var f : pedidos) resultados.add(f.get(20, TimeUnit.SECONDS));
            assertEquals(1, resultados.stream().filter("201"::equals).count());
            assertEquals(19, resultados.stream().filter("409"::equals).count());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void autenticacaoEPermissaoAntecedemPeriodoInvertido() throws Exception {
        String id = reservar();
        for (var caso : Map.of("401", "b".repeat(64), "403", terceiro, "400", dono).entrySet())
            enviar(
                    caso.getKey(),
                    "update_reservation",
                    "token",
                    caso.getValue(),
                    "reservation_id",
                    id,
                    "start_time",
                    "15:50",
                    "end_time",
                    "14:40",
                    "topic",
                    "",
                    "participants",
                    "");
        enviar(
                "404",
                "update_reservation",
                "token",
                dono,
                "reservation_id",
                "999999",
                "start_time",
                "15:50",
                "end_time",
                "14:40",
                "topic",
                "",
                "participants",
                "");
        try (var c = banco.abrir();
                var q =
                        c.prepareStatement(
                                "UPDATE reservations SET date='2020-01-06' WHERE"
                                    + " reservation_id=?")) {
            q.setString(1, id);
            q.executeUpdate();
        }
        enviar(
                "409",
                "update_reservation",
                "token",
                dono,
                "reservation_id",
                id,
                "start_time",
                "15:50",
                "end_time",
                "14:40",
                "topic",
                "",
                "participants",
                "");
    }

    @Test
    void agendaProtegeIdDeReservaDeOutrosUsuarios() {
        String id = reservar();
        var deTerceiro =
                enviar("200", "read_room", "token", terceiro, "room_id", sala, "date", dia);
        var doDono = enviar("200", "read_room", "token", dono, "room_id", sala, "date", dia);
        assertFalse(deTerceiro.toString().contains("reservation_id"));
        assertTrue(doDono.toString().contains("reservation_id"));
        enviar("403", "read_reservation", "token", terceiro, "reservation_id", id);
    }

    @Test
    void cadaProcessadorUsaSeuProprioBanco() throws Exception {
        BancoDados outro = new BancoDados(pasta.resolve("outro.db").toString());
        outro.iniciarBanco();
        var independente = new ProcessadorRequisicoes(outro, new MonitorServidor(outro));
        JsonObject q = new JsonObject();
        q.addProperty("op", "read_user");
        q.addProperty("token", dono);
        assertEquals("401", independente.processar(q, "outro").get("status").getAsString());
        enviar("200", "read_user", "token", dono);
    }

    @Test
    void expiracaoInvalidaTokenSemApagarCadastro() throws Exception {
        try (var c = banco.abrir();
                var q = c.prepareStatement("UPDATE sessions SET last_used=? WHERE token=?")) {
            q.setLong(1, System.currentTimeMillis() - Protocolo.TOKEN_TTL_MS - 1000);
            q.setString(2, dono);
            q.executeUpdate();
        }
        enviar("401", "read_user", "token", dono);
        assertNotNull(login("aluno@teste.com", "teste123"));
    }

    @Test
    void reiniciarPreservaCadastrosSenhasEReservas() throws Exception {
        String id = reservar();
        BancoDados reaberto = new BancoDados(pasta.resolve("teste.db").toString());
        reaberto.iniciarBanco();
        processador = new ProcessadorRequisicoes(reaberto, new MonitorServidor(reaberto));
        assertEquals(
                id,
                enviar("200", "read_reservation", "token", dono, "reservation_id", id)
                        .get("reservation_id")
                        .getAsString());
        enviar("200", "logout", "token", dono);
        assertNotNull(login("aluno@teste.com", "teste123"));
    }

    @Test
    void migraGradeAntigaSemPerderSala() throws Exception {
        Path arquivo = pasta.resolve("legado.db");
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + arquivo);
                var s = c.createStatement()) {
            s.execute(
                    "CREATE TABLE rooms(room_id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT"
                        + " UNIQUE,capacity INTEGER,location TEXT,resources TEXT,room_status"
                        + " TEXT,weekdays TEXT,open_time TEXT,close_time TEXT)");
            s.execute(
                    "INSERT INTO rooms VALUES(7,'Sala Antiga',20,'Bloco"
                        + " A','[]','active','1,2,3,4,5,6','07:30','23:00')");
        }
        BancoDados legado = new BancoDados(arquivo.toString());
        legado.iniciarBanco();
        try (var c = legado.abrir();
                var s = c.createStatement();
                var r =
                        s.executeQuery(
                                "SELECT name,json_array_length(slots) FROM rooms WHERE"
                                    + " room_id=7")) {
            assertTrue(r.next());
            assertEquals("Sala Antiga", r.getString(1));
            assertEquals(102, r.getInt(2));
        }
    }
}
