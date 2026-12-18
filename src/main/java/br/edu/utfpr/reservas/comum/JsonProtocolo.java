package br.edu.utfpr.reservas.comum;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;

/** Configuracao unica e estrita de JSON, sem adaptadores reflexivos ou downloads em runtime. */
public final class JsonProtocolo {
    private JsonProtocolo() {}

    public static final Gson JSON =
            new GsonBuilder().disableHtmlEscaping().setStrictness(Strictness.STRICT).create();
    public static final Gson JSON_FORMATADO =
            new GsonBuilder()
                    .disableHtmlEscaping()
                    .setStrictness(Strictness.STRICT)
                    .serializeNulls()
                    .setPrettyPrinting()
                    .create();

    public static JsonElement analisarElemento(String texto) {
        return JSON.fromJson(texto, JsonElement.class);
    }

    public static JsonObject analisarObjeto(String texto) {
        JsonElement valor = analisarElemento(texto);
        if (!(valor instanceof JsonObject objeto))
            throw new JsonParseException("Objeto JSON esperado");
        return objeto;
    }
}
