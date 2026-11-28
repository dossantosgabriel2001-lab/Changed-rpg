import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Barra de rolagem monocromática compartilhada pelo criador e pela tela do RPG. */
public final class TerminalScrollBarUI extends BasicScrollBarUI {
    private static final Color TRACK = new Color(3, 8, 4);
    private static final Color THUMB = new Color(75, 125, 82);
    private static final Color THUMB_HOVER = new Color(145, 205, 150);
    private static final Color OUTLINE = new Color(105, 155, 110);

    @Override
    protected void configureScrollBarColors() {
        trackColor = TRACK;
        thumbColor = THUMB;
        thumbHighlightColor = THUMB_HOVER;
        thumbDarkShadowColor = OUTLINE;
        thumbLightShadowColor = OUTLINE;
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return createInvisibleArrowButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return createInvisibleArrowButton();
    }

    private JButton createInvisibleArrowButton() {
        JButton button = new JButton();
        button.setFocusable(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setPreferredSize(new Dimension(0, 0));
        button.setMinimumSize(new Dimension(0, 0));
        button.setMaximumSize(new Dimension(0, 0));
        return button;
    }

    @Override
    protected void paintTrack(Graphics graphics, JComponent component, Rectangle bounds) {
        graphics.setColor(TRACK);
        graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        graphics.setColor(OUTLINE);
        if (scrollbar.getOrientation() == JScrollBar.VERTICAL) {
            graphics.drawLine(bounds.x, bounds.y, bounds.x, bounds.y + bounds.height);
        } else {
            graphics.drawLine(bounds.x, bounds.y, bounds.x + bounds.width, bounds.y);
        }
    }

    @Override
    protected void paintThumb(Graphics graphics, JComponent component, Rectangle bounds) {
        if (bounds.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }
        Color color = isThumbRollover() ? THUMB_HOVER : THUMB;
        graphics.setColor(color);
        graphics.fillRect(bounds.x + 2, bounds.y + 2,
                Math.max(1, bounds.width - 4), Math.max(1, bounds.height - 4));
        graphics.setColor(OUTLINE);
        graphics.drawRect(bounds.x + 2, bounds.y + 2,
                Math.max(1, bounds.width - 5), Math.max(1, bounds.height - 5));
    }
}
