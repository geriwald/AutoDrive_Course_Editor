package AutoDriveEditor.GUI;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ToolbarLabelTest {

    @Test
    public void plainTooltipWithShortcut() {
        ToolbarLabel label = ToolbarLabel.fromTooltip("Swap node priority\n\n( Shortcut: P )");
        assertEquals("Swap node priority", label.getTitle());
        assertEquals("P", label.getShortcut());
    }

    @Test
    public void shortcutWithModifier() {
        ToolbarLabel label = ToolbarLabel.fromTooltip("Delete Marker\n\n( Shortcut: Shift + D )");
        assertEquals("Delete Marker", label.getTitle());
        assertEquals("Shift + D", label.getShortcut());
    }

    @Test
    public void htmlTooltipOfTheMoveButton() {
        ToolbarLabel label = ToolbarLabel.fromTooltip("<html>Move nodes<br>( Shortcut: <b> M )</b></html>");
        assertEquals("Move nodes", label.getTitle());
        assertEquals("M", label.getShortcut());
    }

    @Test
    public void htmlTooltipFromGetShortcutText() {
        ToolbarLabel label = ToolbarLabel.fromTooltip("<html>Toggle grid<br> ( Shortcut: <b>G )</b</html>");
        assertEquals("Toggle grid", label.getTitle());
        assertEquals("G", label.getShortcut());
    }

    @Test
    public void tooltipWithoutShortcut() {
        ToolbarLabel label = ToolbarLabel.fromTooltip("Show/Hide dual connections");
        assertEquals("Show/Hide dual connections", label.getTitle());
        assertEquals("", label.getShortcut());
    }

    @Test
    public void shortcutWithoutBrackets() {
        ToolbarLabel label = ToolbarLabel.fromTooltip("Test Button\n\nShortcut: T");
        assertEquals("Test Button", label.getTitle());
        assertEquals("T", label.getShortcut());
    }

    @Test
    public void nullOrEmptyTooltip() {
        assertEquals("", ToolbarLabel.fromTooltip(null).getTitle());
        assertEquals("", ToolbarLabel.fromTooltip("").getShortcut());
    }


    @Test
    public void rowGivesLabelAndShortcutTheirOwnColumns() {
        assertEquals("<html><table cellpadding=0 cellspacing=0><tr><td nowrap width=84>Move</td>"
                        + "<td align=right nowrap width=34><font color=#8c8c8c>M</font></td></tr></table></html>",
                ToolbarLabel.toRowHtml("Move", "M", 84, 34, "#8c8c8c"));
    }

    @Test
    public void rowEscapesSpecialCharacters() {
        assertEquals("<html><table cellpadding=0 cellspacing=0><tr><td nowrap width=60>A &lt;&amp;&gt; B</td>"
                        + "<td align=right nowrap width=30><font color=#000000>&lt;</font></td></tr></table></html>",
                ToolbarLabel.toRowHtml("A <&> B", "<", 60, 30, "#000000"));
    }

    @Test
    public void compactShortcutUsesTheShiftSymbol() {
        assertEquals("\u21e7D", ToolbarLabel.compactShortcut("Shift + D"));
        assertEquals("Ctrl+\u21e7Z", ToolbarLabel.compactShortcut("Ctrl + Shift + Z"));
        assertEquals("Alt+X", ToolbarLabel.compactShortcut("Alt + X"));
        assertEquals("Del", ToolbarLabel.compactShortcut("Delete"));
        assertEquals("M", ToolbarLabel.compactShortcut("M"));
        assertEquals("", ToolbarLabel.compactShortcut(""));
    }

    @Test
    public void sharedShortcutShowsItsPlaceInTheCycle() {
        assertEquals("L 2/3", ToolbarLabel.cycleShortcut("L", 2, 3));
    }
}
