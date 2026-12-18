package br.edu.utfpr.reservas.cliente.ui;

import br.edu.utfpr.reservas.comum.HorariosUtfpr;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.LinkedHashSet;
import java.util.Set;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;

/** Componente Swing de selecao da grade semanal da sala. */
final class SeletorSlots extends JPanel {
    private final Set<String> selecionados = new LinkedHashSet<>();
    private final JTextArea resumo = new JTextArea(2, 16);
    private final JButton escolher = new JButton("Escolher horários na grade");

    SeletorSlots() {
        super(new BorderLayout(4, 4));
        resumo.setEditable(false);
        resumo.setLineWrap(true);
        resumo.setWrapStyleWord(true);
        resumo.setFont(getFont().deriveFont(12f));
        add(escolher, BorderLayout.NORTH);
        add(new JScrollPane(resumo), BorderLayout.CENTER);
        escolher.addActionListener(e -> abrirGrade());
        atualizarResumo();
    }

    String valor() {
        return String.join(",", selecionados);
    }

    void definir(String valor) {
        selecionados.clear();
        for (String codigo : valor.split(","))
            if (HorariosUtfpr.codigoValido(codigo.trim())) selecionados.add(codigo.trim());
        atualizarResumo();
    }

    private void atualizarResumo() {
        resumo.setText(
                selecionados.isEmpty()
                        ? "Nenhum horário selecionado."
                        : String.join(", ", selecionados));
        resumo.setCaretPosition(0);
    }

    private void abrirGrade() {
        String[] colunas = {
            "Aula e horário", "Seg (2)", "Ter (3)", "Qua (4)", "Qui (5)", "Sex (6)", "Sáb (7)"
        };
        DefaultTableModel modelo =
                new DefaultTableModel(colunas, 0) {
                    @Override
                    public Class<?> getColumnClass(int coluna) {
                        return coluna == 0 ? String.class : Boolean.class;
                    }

                    @Override
                    public boolean isCellEditable(int linha, int coluna) {
                        return coluna > 0;
                    }
                };
        for (var aula : HorariosUtfpr.AULAS) {
            Object[] linha = new Object[7];
            linha[0] = aula.codigo() + "  " + aula.inicio() + "–" + aula.fim();
            for (int dia = 2; dia <= 7; dia++)
                linha[dia - 1] = selecionados.contains(dia + aula.codigo());
            modelo.addRow(linha);
        }
        JTable grade = new JTable(modelo);
        grade.setRowHeight(24);
        grade.setFillsViewportHeight(true);
        grade.getTableHeader().setReorderingAllowed(false);
        grade.getColumnModel().getColumn(0).setPreferredWidth(210);
        for (int dia = 1; dia <= 6; dia++)
            grade.getColumnModel().getColumn(dia).setPreferredWidth(90);
        JPanel painel = new JPanel(new BorderLayout(8, 8));
        painel.add(
                new JLabel(
                        "Marque os horários em que a sala funciona. Ex.: 2M1 = segunda, primeira"
                                + " aula da manhã."),
                BorderLayout.NORTH);
        JScrollPane rolagem = new JScrollPane(grade);
        rolagem.setPreferredSize(new Dimension(800, 450));
        painel.add(rolagem, BorderLayout.CENTER);
        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (boolean marcar : new boolean[] {true, false}) {
            JButton botao = new JButton(marcar ? "Marcar todos" : "Desmarcar todos");
            botao.addActionListener(
                    e -> {
                        if (grade.isEditing()) grade.getCellEditor().stopCellEditing();
                        for (int linha = 0; linha < modelo.getRowCount(); linha++)
                            for (int dia = 1; dia <= 6; dia++)
                                modelo.setValueAt(marcar, linha, dia);
                    });
            botoes.add(botao);
        }
        painel.add(botoes, BorderLayout.SOUTH);
        if (JOptionPane.showConfirmDialog(
                        this,
                        painel,
                        "Horários da sala • UTFPR",
                        JOptionPane.OK_CANCEL_OPTION,
                        JOptionPane.PLAIN_MESSAGE)
                == JOptionPane.OK_OPTION) {
            if (grade.isEditing()) grade.getCellEditor().stopCellEditing();
            selecionados.clear();
            for (int dia = 2; dia <= 7; dia++)
                for (int linha = 0; linha < modelo.getRowCount(); linha++)
                    if (Boolean.TRUE.equals(modelo.getValueAt(linha, dia - 1)))
                        selecionados.add(dia + HorariosUtfpr.AULAS.get(linha).codigo());
            atualizarResumo();
        }
    }
}
