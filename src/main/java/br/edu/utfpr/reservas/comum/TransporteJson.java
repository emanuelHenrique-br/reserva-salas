package br.edu.utfpr.reservas.comum;

import static br.edu.utfpr.reservas.comum.JsonProtocolo.JSON;

import com.google.gson.JsonObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/** Enquadramento UTF-8 e LF; limite de requisicoes separado da leitura de respostas. */
public final class TransporteJson {
    private TransporteJson() {}

    public static byte[] lerRequisicao(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int value;
        while ((value = in.read()) != -1) {
            if (value == '\n') return buffer.toByteArray();
            if (buffer.size() < 8192) buffer.write(value);
        }
        return null;
    }

    public static byte[] lerResposta(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int value;
        while ((value = in.read()) != -1) {
            if (value == '\n') return buffer.toByteArray();
            buffer.write(value); // Respostas nao tem limite de tamanho (protocolo 1.6, v2.9.1).
        }
        return null;
    }

    public static String decodificar(byte[] bytes) throws CharacterCodingException {
        return StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
    }

    public static byte[] serializarRequisicao(JsonObject json) throws IOException {
        byte[] bytes = (JSON.toJson(json) + "\n").getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 8192) throw new IOException("Mensagem excede o tamanho maximo");
        return bytes;
    }

    public static byte[] serializarResposta(JsonObject json) throws IOException {
        // Desde a v2.9.1, somente requisicoes tem limite; listagens podem crescer.
        return (JSON.toJson(json) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    public static void enviar(OutputStream out, JsonObject json) throws IOException {
        out.write(serializarResposta(json));
        out.flush();
    }
}
