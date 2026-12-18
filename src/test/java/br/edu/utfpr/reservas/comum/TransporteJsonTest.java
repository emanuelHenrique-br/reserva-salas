package br.edu.utfpr.reservas.comum;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

class TransporteJsonTest {
    @Test
    void limiteContaBytesUtf8EIncluiLf() throws Exception {
        JsonObject pedido = new JsonObject();
        pedido.addProperty("op", "read_room");
        pedido.addProperty("extra", "");
        int overhead = TransporteJson.serializarRequisicao(pedido).length;
        pedido.addProperty("extra", "a".repeat(8192 - overhead));
        assertEquals(8192, TransporteJson.serializarRequisicao(pedido).length);
        pedido.addProperty("extra", "a".repeat(8192 - overhead) + "é");
        assertThrows(IOException.class, () -> TransporteJson.serializarRequisicao(pedido));
    }

    @Test
    void pedidoLongoNaoConsomeOProximoDaConexao() throws Exception {
        var in =
                new ByteArrayInputStream(
                        ("a".repeat(9000) + "\n{}\n").getBytes(StandardCharsets.UTF_8));
        assertEquals(8192, TransporteJson.lerRequisicao(in).length);
        assertEquals("{}", TransporteJson.decodificar(TransporteJson.lerRequisicao(in)));
        assertNull(TransporteJson.lerRequisicao(in));
    }

    @Test
    void listagemPodeUltrapassarLimiteDeRequisicoes() throws Exception {
        JsonObject resposta = new JsonObject();
        resposta.addProperty("message", "Sala de estudos ".repeat(1500));
        byte[] wire = TransporteJson.serializarResposta(resposta);
        assertTrue(wire.length > 8192);
        byte[] recebida = TransporteJson.lerResposta(new ByteArrayInputStream(wire));
        assertEquals(resposta, JsonProtocolo.analisarObjeto(TransporteJson.decodificar(recebida)));
    }

    @Test
    void rejeitaUtf8InvalidoEJsonForaDoContrato() {
        assertThrows(
                CharacterCodingException.class,
                () -> TransporteJson.decodificar(new byte[] {(byte) 255}));
        for (String text : new String[] {"null", "[]", "{}{}", "{\"op\":\"x\",}"})
            assertThrows(JsonParseException.class, () -> JsonProtocolo.analisarObjeto(text), text);
    }
}
