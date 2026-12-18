package br.edu.utfpr.reservas.comum;

import java.util.ArrayList;

import javax.swing.UIManager;

/** Aparencia compartilhada das duas aplicacoes Swing. */
public final class TemaSwing {
    private TemaSwing() {}

    public static void aplicar() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        for (Object chave : new ArrayList<>(UIManager.getLookAndFeelDefaults().keySet())) {
            Object valor = UIManager.get(chave);
            if (valor instanceof javax.swing.plaf.FontUIResource fonte)
                UIManager.put(chave, new javax.swing.plaf.FontUIResource(fonte.deriveFont(14f)));
        }
    }
}
