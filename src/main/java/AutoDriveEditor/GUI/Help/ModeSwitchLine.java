package AutoDriveEditor.GUI.Help;

import javax.swing.*;
import java.awt.*;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * "[right click] the tool button: A / B noun", the current mode in accent: the same line,
 * right under the header, for every tool whose button switches modes.
 */
public class ModeSwitchLine extends JPanel {

    public ModeSwitchLine(List<String> modes, int current, String noun) {
        super(new FlowLayout(FlowLayout.LEFT, 3, 0));
        setOpaque(false);
        add(new JLabel(LegendSymbols.mouse(GestureRow.Mouse.RIGHT_CLICK)));
        add(new JLabel(getLocaleString("help_mode_switch_button")));
        Color dim = UIManager.getColor("Label.disabledForeground");
        for (int i = 0; i < modes.size(); i++) {
            if (i > 0) {
                JLabel slash = new JLabel("/");
                slash.setForeground(dim);
                add(slash);
            }
            JLabel mode = new JLabel(modes.get(i));
            if (i == current) {
                mode.setFont(mode.getFont().deriveFont(Font.BOLD));
                mode.setForeground(ControlText.mouseColour());
            } else {
                mode.setForeground(dim);
            }
            add(mode);
        }
        if (noun != null) add(new JLabel(noun));
    }
}
