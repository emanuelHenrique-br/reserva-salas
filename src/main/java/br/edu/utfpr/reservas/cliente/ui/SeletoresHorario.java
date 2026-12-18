package br.edu.utfpr.reservas.cliente.ui;

import br.edu.utfpr.reservas.comum.HorariosUtfpr;

import javax.swing.JComboBox;

/** Monta os seletores de inicio e fim com a mesma tabela usada na validacao. */
public final class SeletoresHorario {
    private SeletoresHorario() {}

    public static JComboBox<OpcaoHorario> seletorHorario(boolean inicio, String op) {
        JComboBox<OpcaoHorario> seletor = new JComboBox<>();
        seletor.addItem(
                new OpcaoHorario(
                        "",
                        op.equals("update_reservation")
                                ? "Manter atual"
                                : op.equals("list_rooms")
                                        ? "Não filtrar"
                                        : "Selecione um horário"));
        for (var aula : HorariosUtfpr.AULAS) {
            String hora = inicio ? aula.inicio() : aula.fim();
            seletor.addItem(new OpcaoHorario(hora, aula.codigo() + " — " + hora));
        }
        return seletor;
    }
}
