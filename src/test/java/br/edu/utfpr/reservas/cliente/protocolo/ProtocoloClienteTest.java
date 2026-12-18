package br.edu.utfpr.reservas.cliente.protocolo;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;

import org.junit.jupiter.api.Test;

import java.io.IOException;

class ProtocoloClienteTest {
    private static final String TOKEN = "a".repeat(64);

    private JsonObject resposta(String status) {
        JsonObject json = new JsonObject();
        json.addProperty("status", status);
        return json;
    }

    @Test
    void errosDeNegocioMantemASessao() throws Exception {
        var pedido = ProtocoloCliente.pedido("update_reservation", TOKEN);
        for (String status : new String[] {"400", "403", "404", "409", "500"})
            assertEquals(
                    new EstadoSessao(TOKEN, "user"),
                    ProtocoloCliente.sessaoApos(resposta(status), pedido, TOKEN, "user"));
    }

    @Test
    void somenteLogoutConfirmadoLimpaSessao() throws Exception {
        var pedido = ProtocoloCliente.pedido("logout", TOKEN);
        assertEquals(
                TOKEN, ProtocoloCliente.sessaoApos(resposta("500"), pedido, TOKEN, "user").token());
        assertNull(ProtocoloCliente.sessaoApos(resposta("200"), pedido, TOKEN, "user").token());
    }

    @Test
    void tokenExpiradoVoltaAoLogin() throws Exception {
        var estado =
                ProtocoloCliente.sessaoApos(
                        resposta("401"),
                        ProtocoloCliente.pedido("read_room", TOKEN),
                        TOKEN,
                        "user");
        assertNull(estado.token());
        assertNull(estado.role());
    }

    @Test
    void naoAceitaLoginComTokenOuPerfilInvalido() {
        var pedido = ProtocoloCliente.pedido("login", null);
        var response = resposta("200");
        response.addProperty("token", TOKEN);
        response.addProperty("role", "superuser");
        assertThrows(
                IOException.class, () -> ProtocoloCliente.sessaoApos(response, pedido, null, null));
        response.addProperty("role", "user");
        response.addProperty("token", "invalido");
        assertThrows(
                IOException.class, () -> ProtocoloCliente.sessaoApos(response, pedido, null, null));
    }
}
