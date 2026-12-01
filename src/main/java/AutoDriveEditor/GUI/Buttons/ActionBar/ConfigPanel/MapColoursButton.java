package AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel;

import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.OptionsBaseButton;
import AutoDriveEditor.GUI.Speed.MapColours;
import AutoDriveEditor.GUI.Speed.MapColours.Links;
import AutoDriveEditor.GUI.Speed.MapColours.Nodes;
import AutoDriveEditor.GUI.View.ViewState;
import AutoDriveEditor.Managers.IconManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.geom.Ellipse2D;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.createAnimButton;

/**
 * The action bar's Map colours button: a menu with the Nodes (Type, Speed) and Links (Direction,
 * Priority, Speed) choices of {@link MapColours}. Its palette carries an accent dot while either
 * group is off its default, so a recoloured map never goes unnoticed.
 */
public class MapColoursButton extends OptionsBaseButton {

    public MapColoursButton(JPanel panel) {
        Icon icon = new BadgedIcon(IconManager.getSVGIcon(IconManager.MAP_COLOURS_ICON, 20, 20));
        button = createAnimButton(new ScaleAnimIcon(icon, false, 20, 20), panel, null, null, false, true, this);
        // the speed view switched elsewhere, a mode chosen here: the badge follows
        ViewState.addListener(button::repaint);
    }

    @Override
    public String getButtonID() { return "MapColoursButton"; }

    @Override
    public String getButtonAction() { return "ActionBarButton"; }

    @Override
    public String getButtonPanel() { return "ActionBar"; }

    @Override
    public void setEnabled(boolean enabled) {}

    @Override
    public void actionPerformed(ActionEvent e) {
        super.actionPerformed(e);
        menu().show(button, 0, button.getHeight());
    }

    /** @return true while the icon shows its badge: a group is not on its default */
    public boolean showsBadge() { return !MapColours.isDefault(); }

    /** The menu as it opens now, the current choices checked. */
    public JPopupMenu menu() {
        JPopupMenu menu = new JPopupMenu();
        menu.add(header("mapcolours_nodes"));
        ButtonGroup nodes = new ButtonGroup();
        for (Nodes mode : Nodes.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(getLocaleString(mode.localeKey), MapColours.nodes() == mode);
            item.setName(mode.localeKey);
            item.addActionListener(e -> MapColours.setNodes(mode));
            nodes.add(item);
            menu.add(item);
        }
        menu.addSeparator();
        menu.add(header("mapcolours_links"));
        ButtonGroup links = new ButtonGroup();
        for (Links mode : Links.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(getLocaleString(mode.localeKey), MapColours.links() == mode);
            item.setName(mode.localeKey);
            item.addActionListener(e -> MapColours.setLinks(mode));
            links.add(item);
            menu.add(item);
        }
        return menu;
    }

    private static JLabel header(String key) {
        JLabel label = new JLabel(getLocaleString(key));
        label.putClientProperty("FlatLaf.style", "font: -1 bold");
        label.setForeground(UIManager.getColor("Label.disabledForeground"));
        label.setBorder(BorderFactory.createEmptyBorder(4, 8, 2, 8));
        return label;
    }

    /** The palette, with an accent dot at its top right while the map colours are not the defaults. */
    private final class BadgedIcon implements Icon {
        private final Icon palette;

        BadgedIcon(Icon palette) { this.palette = palette; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            palette.paintIcon(c, g, x, y);
            if (!showsBadge()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color accent = UIManager.getColor("Component.accentColor");
            double d = 8, bx = x + getIconWidth() - d, by = y;
            // a ring of the bar's ground around the dot, so it reads over the palette
            Color ground = UIManager.getColor("Panel.background");
            g2.setColor(ground != null ? ground : Color.WHITE);
            g2.fill(new Ellipse2D.Double(bx - 1.5, by - 1.5, d + 3, d + 3));
            g2.setColor(accent != null ? accent : new Color(0x3574F0));
            g2.fill(new Ellipse2D.Double(bx, by, d, d));
            g2.dispose();
        }

        @Override
        public int getIconWidth() { return palette.getIconWidth(); }

        @Override
        public int getIconHeight() { return palette.getIconHeight(); }
    }
}
