package br.edu.utfpr.reservas.cliente.ui;

import com.google.gson.JsonObject;

/** Dados de apresentacao usados pelos componentes da interface. */
public record ResultadoAcao(
        JsonObject resposta, JsonObject agenda, String avisoAgenda, JsonObject listaAtualizada) {
    ResultadoAcao(JsonObject resposta, JsonObject agenda, String avisoAgenda) {
        this(resposta, agenda, avisoAgenda, null);
    }
}
