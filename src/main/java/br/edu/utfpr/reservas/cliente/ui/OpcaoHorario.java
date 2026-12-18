package br.edu.utfpr.reservas.cliente.ui;

/** Dados de apresentacao usados pelos componentes da interface. */
public record OpcaoHorario(String hora, String descricao) {
    @Override
    public String toString() {
        return descricao;
    }
}
