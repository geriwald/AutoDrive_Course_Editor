package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.Managers.ShortcutManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/** Cancel and Apply of what is pending: large buttons, Apply the primary one; their shortcuts are in their tooltips. */
final class ApplyCancel {

    final JButton cancel, apply;
    final JPanel row = new JPanel(new MigLayout("insets 0, gap 8 0", "[]push[][]"));

    /** @param leading shown left of the buttons, centred on them (e.g. the pending count), or null */
    ApplyCancel(JComponent leading, String cancelWhatKey, Runnable onCancel, String applyWhatKey, Runnable onApply) {
        String esc = shortcutOf(ShortcutManager.ShortcutID.CANCEL_SHORTCUT, "Esc");
        String enter = shortcutOf(ShortcutManager.ShortcutID.APPLY_CURVE_SHORTCUT, "Enter");
        cancel = button(getLocaleString("toolpanel_pending_cancel"));
        ToolToolTip.install(cancel, getLocaleString("toolpanel_name_PendingCancel"), getLocaleString(cancelWhatKey), esc, null);
        cancel.addActionListener(e -> onCancel.run());
        apply = button(getLocaleString("toolpanel_pending_apply"));
        // the primary action, filled with the accent like a default button
        apply.putClientProperty("FlatLaf.style", "background: $Component.accentColor; foreground: #fff; "
                + "borderColor: $Component.accentColor; focusedBorderColor: $Component.focusColor; hoverBackground: darken($Component.accentColor,6%); "
                + "pressedBackground: darken($Component.accentColor,12%)");
        apply.setFont(ToolPanel.textFont().deriveFont(Font.BOLD));
        ToolToolTip.install(apply, getLocaleString("toolpanel_name_PendingApply"), getLocaleString(applyWhatKey), enter, null);
        apply.addActionListener(e -> onApply.run());
        row.setOpaque(false);
        row.add(leading != null ? leading : new JLabel(), "aligny center, wmin 0");
        row.add(cancel);
        row.add(apply);
    }

    private static JButton button(String text) {
        JButton b = new ToolToolTip.Button(text, null);
        // larger than an ordinary button: the two actions that end the work in progress
        b.setMargin(new Insets(6, 18, 6, 18));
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
