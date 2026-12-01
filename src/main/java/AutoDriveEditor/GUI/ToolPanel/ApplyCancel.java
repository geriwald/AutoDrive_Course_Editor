package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Help.KeyIcon;
import AutoDriveEditor.Managers.ShortcutManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/** Cancel and Apply of what is pending: large buttons, each with its key cap under its word; Apply is the primary one. */
final class ApplyCancel {

    private static final int KEY_HEIGHT = 16;
    private static final String MARGIN = "margin: 5,16,5,16";

    final JButton cancel, apply;
    final JPanel row = new JPanel(new MigLayout("insets 0, gap 8 0", "push[][]"));

    ApplyCancel(String cancelWhatKey, Runnable onCancel, String applyWhatKey, Runnable onApply) {
        String esc = shortcutOf(ShortcutManager.ShortcutID.CANCEL_SHORTCUT, "Esc");
        String enter = shortcutOf(ShortcutManager.ShortcutID.APPLY_CURVE_SHORTCUT, "Enter");
        cancel = button(getLocaleString("toolpanel_pending_cancel"), esc);
        ToolToolTip.install(cancel, getLocaleString("toolpanel_name_PendingCancel"), getLocaleString(cancelWhatKey), esc, null);
        cancel.putClientProperty("FlatLaf.style", MARGIN);
        cancel.addActionListener(e -> onCancel.run());
        apply = button(getLocaleString("toolpanel_pending_apply"), enter);
        // the primary action, filled with the accent like a default button
        apply.putClientProperty("FlatLaf.style", MARGIN + "; background: $Component.accentColor; foreground: #fff; "
                + "borderColor: $Component.accentColor; focusedBorderColor: $Component.focusColor; hoverBackground: darken($Component.accentColor,6%); "
                + "pressedBackground: darken($Component.accentColor,12%)");
        apply.setFont(ToolPanel.textFont().deriveFont(Font.BOLD));
        ToolToolTip.install(apply, getLocaleString("toolpanel_name_PendingApply"), getLocaleString(applyWhatKey), enter, null);
        apply.addActionListener(e -> onApply.run());
        row.setOpaque(false);
        row.add(cancel);
        row.add(apply);
    }

    // the word, and under it the key cap of its shortcut, as everywhere else
    private static JButton button(String text, String key) {
        JButton b = new ToolToolTip.Button(text, KeyIcon.of(key, KEY_HEIGHT));
        b.setVerticalTextPosition(SwingConstants.TOP);
        b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setIconTextGap(4);
        b.setFont(ToolPanel.textFont());
        b.setRequestFocusEnabled(false);
        return b;
    }

    private static String shortcutOf(ShortcutManager.ShortcutID id, String fallback) {
        Shortcut s = ShortcutManager.getUserShortcutByID(id);
        String text = s == null ? "" : s.getShortcutString();
        return text.isEmpty() ? fallback : text;
    }
}
