package br.edu.utfpr.reservas.comum;

import static org.junit.jupiter.api.Assertions.*;

import br.edu.utfpr.reservas.comum.ui.BuscaMensagens;

import org.junit.jupiter.api.Test;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.*;

class BuscaMensagensTest {
    private List<Component> componentes(Component raiz) {
        List<Component> todos = new ArrayList<>();
        todos.add(raiz);
        if (raiz instanceof Container container)
            for (Component c : container.getComponents()) todos.addAll(componentes(c));
        return todos;
    }

    @Test
    void navegaEntreOcorrenciasEDestacaAsDuasVisualizacoes() throws Exception {
        SwingUtilities.invokeAndWait(
                () -> {
                    JTextArea texto = new JTextArea("Alpha beta ALPHA");
                    JTextArea espelho = new JTextArea(texto.getDocument());
                    try (var busca = new BuscaMensagens(texto, espelho)) {
                        AtomicInteger navegacoes = new AtomicInteger();
                        var barra =
                                busca.criarBarraBusca(
                                        new JPanel(), () -> {}, navegacoes::incrementAndGet);
                        var controles = componentes(barra);
                        JTextField campo =
                                (JTextField)
                                        controles.stream()
                                                .filter(JTextField.class::isInstance)
                                                .findFirst()
                                                .orElseThrow();
                        campo.setText("alpha");
                        assertTrue(busca.ativa());
                        assertEquals(1, texto.getHighlighter().getHighlights().length);
                        assertEquals(1, espelho.getHighlighter().getHighlights().length);
                        assertTrue(
                                controles.stream()
                                        .filter(JLabel.class::isInstance)
                                        .map(JLabel.class::cast)
                                        .anyMatch(l -> l.getText().startsWith("1 de 2")));
                        JButton proxima =
                                controles.stream()
                                        .filter(JButton.class::isInstance)
                                        .map(JButton.class::cast)
                                        .filter(b -> b.getText().equals("Próxima"))
                                        .findFirst()
                                        .orElseThrow();
                        proxima.doClick(0);
                        assertEquals(1, navegacoes.get());
                        assertTrue(
                                controles.stream()
                                        .filter(JLabel.class::isInstance)
                                        .map(JLabel.class::cast)
                                        .anyMatch(l -> l.getText().startsWith("2 de 2")));
                    }
                    assertEquals(0, texto.getHighlighter().getHighlights().length);
                });
    }

    @Test
    void buscaLiteralNaoDeixaDestaquesDuplicadosNoServidor() throws Exception {
        SwingUtilities.invokeAndWait(
                () -> {
                    JTextArea texto = new JTextArea("[sala] Sala");
                    try (var busca = new BuscaMensagens(texto, texto)) {
                        var barra = busca.criarBarraBusca(new JPanel(), () -> {}, () -> {});
                        JTextField campo =
                                (JTextField)
                                        componentes(barra).stream()
                                                .filter(JTextField.class::isInstance)
                                                .findFirst()
                                                .orElseThrow();
                        campo.setText("[sala]");
                        assertEquals(1, texto.getHighlighter().getHighlights().length);
                        campo.setText("");
                        assertFalse(busca.ativa());
                        assertEquals(0, texto.getHighlighter().getHighlights().length);
                    }
                });
    }
}
