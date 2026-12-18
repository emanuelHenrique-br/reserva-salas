package br.edu.utfpr.reservas.comum.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Busca compartilhada pelos logs das duas interfaces, com atalhos, destaque e acompanhamento do
 * documento.
 */
public final class BuscaMensagens implements AutoCloseable {
    private final JTextArea registrosMensagens;
    private final JTextArea mensagensAoVivo;
    private final java.util.List<JTextArea> alvos;
    private Runnable exibirMensagens = () -> {};

    public BuscaMensagens(JTextArea principal, JTextArea espelho) {
        this.registrosMensagens = principal;
        this.mensagensAoVivo = espelho;
        this.alvos = java.util.stream.Stream.of(principal, espelho).distinct().toList();
    }

    private final JTextField termoBusca = new JTextField(22);

    private final JButton buscarAnterior = new JButton("Anterior");

    private final JButton buscarProxima = new JButton("Próxima");

    private final JButton limparBusca = new JButton("Limpar busca");

    private final JLabel resultadoBusca = new JLabel();

    private final java.util.List<int[]> ocorrenciasBusca = new ArrayList<>();

    private final Map<JTextArea, Object> destaquesBusca = new IdentityHashMap<>();

    private javax.swing.text.Position posicaoBusca;

    private int ocorrenciaAtual = -1;

    private final javax.swing.Timer atualizacaoBusca =
            new javax.swing.Timer(100, e -> atualizarBusca(false));

    public JComponent criarBarraBusca(
            JComponent destino, Runnable abrirBusca, Runnable exibirMensagens) {
        this.exibirMensagens = exibirMensagens;
        JPanel barra = new JPanel(new BorderLayout(8, 4));
        barra.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        JPanel linha = new JPanel(new BorderLayout(8, 0));
        JLabel rotulo = new JLabel("Buscar (Ctrl+F):");
        rotulo.setLabelFor(termoBusca);
        linha.add(rotulo, BorderLayout.WEST);
        linha.add(termoBusca, BorderLayout.CENTER);
        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        botoes.add(buscarAnterior);
        botoes.add(buscarProxima);
        botoes.add(limparBusca);
        linha.add(botoes, BorderLayout.EAST);
        barra.add(linha, BorderLayout.NORTH);
        barra.add(resultadoBusca, BorderLayout.SOUTH);
        termoBusca.setToolTipText(
                "Busca nas mensagens desta conexão, sem diferenciar maiúsculas de minúsculas."
                    + " Enter: próxima; Shift+Enter: anterior; Esc: limpar.");
        termoBusca.addActionListener(e -> navegarBusca(1));
        buscarAnterior.addActionListener(e -> navegarBusca(-1));
        buscarProxima.addActionListener(e -> navegarBusca(1));
        limparBusca.addActionListener(
                e -> {
                    termoBusca.setText("");
                    termoBusca.requestFocusInWindow();
                });
        termoBusca
                .getDocument()
                .addDocumentListener(
                        new javax.swing.event.DocumentListener() {
                            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                                atualizarBusca(true);
                            }

                            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                                atualizarBusca(true);
                            }

                            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                                atualizarBusca(true);
                            }
                        });
        atualizacaoBusca.setRepeats(false);
        registrosMensagens
                .getDocument()
                .addDocumentListener(
                        new javax.swing.event.DocumentListener() {
                            private void atualizar() {
                                if (!termoBusca.getText().isEmpty()
                                        && !atualizacaoBusca.isRunning()) atualizacaoBusca.start();
                            }

                            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                                atualizar();
                            }

                            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                                atualizar();
                            }

                            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                                atualizar();
                            }
                        });
        // A administração embutida conserva o Ctrl+F do servidor nas outras abas.

        atalhoBusca(destino, "control F", "abrir-busca", abrirBusca);
        atalhoBusca(destino, "F3", "proxima-busca", () -> navegarBusca(1));
        atalhoBusca(destino, "shift F3", "anterior-busca", () -> navegarBusca(-1));
        termoBusca.getInputMap().put(KeyStroke.getKeyStroke("shift ENTER"), "anterior-busca");
        termoBusca
                .getActionMap()
                .put("anterior-busca", destino.getActionMap().get("anterior-busca"));
        termoBusca.getInputMap().put(KeyStroke.getKeyStroke("ESCAPE"), "limpar-busca");
        termoBusca
                .getActionMap()
                .put(
                        "limpar-busca",
                        new AbstractAction() {
                            @Override
                            public void actionPerformed(java.awt.event.ActionEvent e) {
                                termoBusca.setText("");
                                registrosMensagens.requestFocusInWindow();
                            }
                        });
        atualizarBusca(true);
        return barra;
    }

    private void atalhoBusca(JComponent destino, String tecla, String nome, Runnable acao) {
        destino.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(tecla), nome);
        destino.getActionMap()
                .put(
                        nome,
                        new AbstractAction() {
                            @Override
                            public void actionPerformed(java.awt.event.ActionEvent e) {
                                acao.run();
                            }
                        });
    }

    private void atualizarBusca(boolean reiniciar) {
        int inicioAnterior = posicaoBusca == null ? 0 : posicaoBusca.getOffset();
        boolean tinhaOcorrencia = posicaoBusca != null;
        ocorrenciasBusca.clear();
        ocorrenciaAtual = -1;
        String termo = termoBusca.getText();
        if (!termo.isEmpty()) {
            var padrao =
                    java.util.regex.Pattern.compile(
                            java.util.regex.Pattern.quote(termo),
                            java.util.regex.Pattern.CASE_INSENSITIVE
                                    | java.util.regex.Pattern.UNICODE_CASE);
            var encontrados = padrao.matcher(registrosMensagens.getText());
            while (encontrados.find())
                ocorrenciasBusca.add(new int[] {encontrados.start(), encontrados.end()});
        }
        boolean encontrou = !ocorrenciasBusca.isEmpty();
        buscarAnterior.setEnabled(encontrou);
        buscarProxima.setEnabled(encontrou);
        limparBusca.setEnabled(!termo.isEmpty());
        if (encontrou) {
            ocorrenciaAtual = 0;
            if (!reiniciar)
                for (int i = 0; i < ocorrenciasBusca.size(); i++)
                    if (ocorrenciasBusca.get(i)[0] >= inicioAnterior) {
                        ocorrenciaAtual = i;
                        break;
                    }
            destacarBusca(reiniciar || !tinhaOcorrencia);
        } else {
            limparDestaquesBusca();
            posicaoBusca = null;
            resultadoBusca.setText(
                    termo.isEmpty()
                            ? "Digite um texto para buscar nas mensagens."
                            : "Nenhuma ocorrência encontrada.");
            if (termo.isEmpty()) rolarMensagens(registrosMensagens.getDocument().getLength());
        }
    }

    private void limparDestaquesBusca() {
        for (var destaque : destaquesBusca.entrySet())
            destaque.getKey().getHighlighter().removeHighlight(destaque.getValue());
        destaquesBusca.clear();
    }

    private void destacarBusca(boolean rolar) {
        limparDestaquesBusca();
        int[] trecho = ocorrenciasBusca.get(ocorrenciaAtual);
        try {
            var cor =
                    new javax.swing.text.DefaultHighlighter.DefaultHighlightPainter(
                            new Color(255, 221, 100));
            for (JTextArea area : alvos)
                destaquesBusca.put(
                        area, area.getHighlighter().addHighlight(trecho[0], trecho[1], cor));
            posicaoBusca = registrosMensagens.getDocument().createPosition(trecho[0]);
            resultadoBusca.setText(
                    (ocorrenciaAtual + 1)
                            + " de "
                            + ocorrenciasBusca.size()
                            + (ocorrenciasBusca.size() == 1 ? " ocorrência" : " ocorrências"));
            if (rolar) rolarMensagens(trecho[0]);
        } catch (javax.swing.text.BadLocationException e) {
            limparDestaquesBusca();
            posicaoBusca = null;
            resultadoBusca.setText("As mensagens mudaram. Repita a busca.");
        }
    }

    private void rolarMensagens(int posicao) {
        registrosMensagens.setCaretPosition(posicao);
        mensagensAoVivo.setCaretPosition(posicao);
    }

    private void navegarBusca(int sentido) {
        exibirMensagens.run();
        atualizarBusca(false);
        if (ocorrenciasBusca.isEmpty()) {
            termoBusca.requestFocusInWindow();
            return;
        }
        ocorrenciaAtual = Math.floorMod(ocorrenciaAtual + sentido, ocorrenciasBusca.size());
        destacarBusca(true);
    }

    public void focar(String selecionado) {
        if (selecionado != null && !selecionado.contains("\n")) termoBusca.setText(selecionado);
        SwingUtilities.invokeLater(
                () -> {
                    termoBusca.requestFocusInWindow();
                    termoBusca.selectAll();
                });
    }

    @Override
    public void close() {
        atualizacaoBusca.stop();
        limparDestaquesBusca();
    }

    public boolean ativa() {
        return !termoBusca.getText().isEmpty();
    }

    public void rolarPara(int posicao) {
        rolarMensagens(posicao);
    }
}
