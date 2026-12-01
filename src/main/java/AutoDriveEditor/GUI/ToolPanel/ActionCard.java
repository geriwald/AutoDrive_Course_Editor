package AutoDriveEditor.GUI.ToolPanel;

import javax.swing.*;

/**
 * A card that runs an action, such as Resample: drawn like the option cards (icon on top, label
 * under it), but it never stays selected. Disabled, it is greyed out and its tooltip says why.
 */
public class ActionCard extends OptionCard {

    public ActionCard(String text, Glyph glyph, Runnable action) {
        super(text, glyph, action);
        // a push model: pressed while clicked, never selected
        setModel(new DefaultButtonModel());
    }
}
