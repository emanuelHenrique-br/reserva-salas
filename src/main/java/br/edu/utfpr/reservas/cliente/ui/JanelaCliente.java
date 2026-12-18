package br.edu.utfpr.reservas.cliente.ui;

import static br.edu.utfpr.reservas.comum.Protocolo.VERSAO_PROTOCOLO;

import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.JFrame;

/** Janela principal e encerramento da sessao do cliente. */
public final class JanelaCliente extends JFrame {
    private final PainelCliente painel;

    public JanelaCliente() {
        super("Salas • Cliente | Protocolo " + VERSAO_PROTOCOLO);
        painel = new PainelCliente(this::dispose);
        setContentPane(painel);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 720));
        setSize(1380, 860);
        setLocationRelativeTo(null);
        addWindowListener(
                new WindowAdapter() {
                    @Override
                    public void windowClosing(WindowEvent e) {
                        painel.desconectar(true);
                    }
                });
    }
}
