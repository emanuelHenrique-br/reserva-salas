package br.edu.utfpr.reservas.cliente.ui;

import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.numeroOpcao;

/** Dados de apresentacao usados pelos componentes da interface. */
public record Operacao(String op, String nome, String campos, String ajuda) {
    @Override
    public String toString() {
        String item =
                switch (op) {
                    case "read_room", "check_availability" -> "b";
                    case "list_reservations", "read_reservation" -> "c";
                    case "create_reservation" -> "d";
                    case "update_reservation" -> "e";
                    case "delete_reservation" -> "f";
                    default -> "";
                };
        return numeroOpcao(op) + " - " + (item.isEmpty() ? "" : item + ") ") + nome;
    }
}
