package br.edu.utfpr.reservas.cliente.ui;

import java.awt.Color;
import java.awt.Font;
import java.util.Objects;

import javax.swing.BorderFactory;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/** Componente Swing de cores e separacao visual da agenda. */
final class RenderizadorAgenda extends javax.swing.table.DefaultTableCellRenderer {
    private final javax.swing.border.Border separadorSala =
            BorderFactory.createMatteBorder(4, 0, 0, 0, new Color(0x64748B));

    @Override
    public java.awt.Component getTableCellRendererComponent(
            JTable tabela, Object valor, boolean selecionada, boolean foco, int linha, int coluna) {
        super.getTableCellRendererComponent(tabela, valor, selecionada, foco, linha, coluna);
        int indice = tabela.convertRowIndexToModel(linha);
        DefaultTableModel modelo = (DefaultTableModel) tabela.getModel();
        String situacao = modelo.getValueAt(indice, modelo.findColumn("Situação")).toString();
        boolean livre = situacao.equals("Livre"), ocupado = situacao.equals("Ocupado");
        setBackground(
                livre
                        ? new Color(selecionada ? 0xB9DEC5 : 0xDFF3E4)
                        : ocupado
                                ? new Color(selecionada ? 0xEFBABA : 0xFBE0E0)
                                : new Color(selecionada ? 0xD4DBE4 : 0xECEFF3));
        setForeground(new Color(livre ? 0x17552C : ocupado ? 0x842626 : 0x475569));
        int colunaSala = modelo.findColumn("ID da sala");
        boolean inicioSala = linha == 0;
        if (colunaSala >= 0 && linha > 0) {
            int anterior = tabela.convertRowIndexToModel(linha - 1);
            inicioSala =
                    !Objects.equals(
                            modelo.getValueAt(indice, colunaSala),
                            modelo.getValueAt(anterior, colunaSala));
            if (inicioSala)
                setBorder(BorderFactory.createCompoundBorder(separadorSala, getBorder()));
        }
        boolean destacarSala =
                colunaSala >= 0
                        && inicioSala
                        && (coluna == colunaSala || coluna == modelo.findColumn("Sala"));
        setFont(destacarSala ? tabela.getFont().deriveFont(Font.BOLD) : tabela.getFont());
        setToolTipText(
                situacao
                        + (ocupado
                                ? " • Reservado por: "
                                        + modelo.getValueAt(
                                                indice, modelo.findColumn("Reservado por"))
                                : ""));
        return this;
    }
}
