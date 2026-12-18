package br.edu.utfpr.reservas.cliente;

import static br.edu.utfpr.reservas.cliente.ConsoleCliente.modoGrafico;

import br.edu.utfpr.reservas.cliente.terminal.ClienteTerminal;
import br.edu.utfpr.reservas.cliente.ui.JanelaCliente;
import br.edu.utfpr.reservas.comum.TemaSwing;

import java.util.Arrays;

import javax.swing.SwingUtilities;

/** Entrada do cliente; a janela e o terminal compartilham protocolo e conexao. */
public final class ClienteApp {
    private ClienteApp() {}

    public static void main(String[] args) {
        if (Arrays.asList(args).contains("--terminal")) {
            ClienteTerminal.executar(args);
            return;
        }
        modoGrafico = true;
        SwingUtilities.invokeLater(
                () -> {
                    TemaSwing.aplicar();
                    new JanelaCliente().setVisible(true);
                });
    }
}
