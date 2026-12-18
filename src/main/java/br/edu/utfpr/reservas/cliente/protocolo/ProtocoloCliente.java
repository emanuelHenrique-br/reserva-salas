package br.edu.utfpr.reservas.cliente.protocolo;

import static br.edu.utfpr.reservas.cliente.ConsoleCliente.exibir;

import br.edu.utfpr.reservas.cliente.rede.ConexaoCliente;
import br.edu.utfpr.reservas.comum.JsonProtocolo;
import br.edu.utfpr.reservas.comum.TransporteJson;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.Set;

/**
 * Constroi pedidos, valida respostas e aplica as transicoes de sessao compartilhadas pelas duas
 * interfaces.
 */
public final class ProtocoloCliente {
    private ProtocoloCliente() {}

    public static JsonObject pedido(String op, String token) {
        JsonObject request = new JsonObject();
        request.addProperty("op", op);
        if (!op.equals("register") && !op.equals("login")) request.addProperty("token", token);
        return request;
    }

    public static JsonObject receber(ConexaoCliente conexao, JsonObject request)
            throws IOException {
        byte[] bytes = conexao.trocar(request);
        String texto = TransporteJson.decodificar(bytes);
        JsonObject response = JsonProtocolo.analisarObjeto(texto);
        exibir("SERVIDOR -> CLIENTE", response);
        for (String campo : new String[] {"op", "status", "message"}) {
            if (!response.has(campo)
                    || !response.get(campo).isJsonPrimitive()
                    || !response.getAsJsonPrimitive(campo).isString())
                throw new IOException("Resposta invalida: " + campo);
        }
        String op = response.get("op").getAsString();
        if (!op.equals(request.get("op").getAsString() + "_response") && !op.equals("error"))
            throw new IOException("Resposta de outra operacao.");
        String status = response.get("status").getAsString();
        if (!status.matches("[0-9]{3}")) throw new IOException("Status recebido invalido.");
        return response;
    }

    public static EstadoSessao sessaoApos(
            JsonObject response, JsonObject request, String token, String role) throws IOException {
        String status = response.get("status").getAsString();
        String sent = request.get("op").getAsString();
        if (status.equals("401")
                || (status.equals("200") && Set.of("logout", "delete_user").contains(sent))) {
            token = null;
            role = null;
        }
        if (sent.equals("login") && status.equals("200")) {
            if (!response.has("token")
                    || !response.get("token").isJsonPrimitive()
                    || !response.getAsJsonPrimitive("token").isString()
                    || !response.get("token").getAsString().matches("[a-f0-9]{64}"))
                throw new IOException("Token recebido invalido.");
            role = perfilRecebido(response);
            token = response.get("token").getAsString();
        }
        if (sent.equals("read_user") && status.equals("200")) role = perfilRecebido(response);
        return new EstadoSessao(token, role);
    }

    public static String perfilRecebido(JsonObject response) throws IOException {
        JsonElement perfil = response.get("role");
        if (perfil == null
                || !perfil.isJsonPrimitive()
                || !perfil.getAsJsonPrimitive().isString()
                || !Set.of("user", "admin").contains(perfil.getAsString()))
            throw new IOException("Perfil recebido invalido.");
        return perfil.getAsString();
    }

    public static boolean filtroOpcional(String op, String campo) {
        return op.equals("list_rooms")
                || op.equals("read_room") && Set.of("room_id", "date").contains(campo)
                || op.equals("list_reservations")
                        && Set.of("scope", "date", "room_id").contains(campo);
    }
}
