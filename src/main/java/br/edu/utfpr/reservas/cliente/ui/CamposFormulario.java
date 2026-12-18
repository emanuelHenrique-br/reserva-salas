package br.edu.utfpr.reservas.cliente.ui;

import java.awt.Dimension;
import java.awt.GridBagLayout;

import javax.swing.JPanel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;

/** Componente Swing de rolagem responsiva dos formularios. */
final class CamposFormulario extends JPanel implements Scrollable {
    CamposFormulario() {
        super(new GridBagLayout());
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    @Override
    public int getScrollableUnitIncrement(java.awt.Rectangle area, int orientacao, int sentido) {
        return 24;
    }

    @Override
    public int getScrollableBlockIncrement(java.awt.Rectangle area, int orientacao, int sentido) {
        return Math.max(
                24, (orientacao == SwingConstants.VERTICAL ? area.height : area.width) - 24);
    }
}
