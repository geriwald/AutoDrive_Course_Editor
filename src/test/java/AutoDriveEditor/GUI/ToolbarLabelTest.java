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
    public void rowPutsTheShortcutGreyedAtTheRightEdge() {
        assertEquals("<html><table cellpadding=0 cellspacing=0 width=118><tr><td nowrap>Move</td>"
                        + "<td align=right nowrap><font color=#8c8c8c>M</font></td></tr></table></html>",
                ToolbarLabel.fromTooltip("Move nodes\n\n( Shortcut: M )").toRowHtml("Move", 118, "#8c8c8c"));
    }

    @Test
    public void rowWithoutShortcutHasAnEmptyRightCell() {
        assertEquals("<html><table cellpadding=0 cellspacing=0 width=118><tr><td nowrap>Nodes</td>"
                        + "<td align=right nowrap><font color=#8c8c8c></font></td></tr></table></html>",
                ToolbarLabel.fromTooltip("Show/Hide nodes").toRowHtml("Nodes", 118, "#8c8c8c"));
    }

    @Test
    public void rowEscapesSpecialCharacters() {
        assertEquals("<html><table cellpadding=0 cellspacing=0 width=90><tr><td nowrap>A &lt;&amp;&gt; B</td>"
                        + "<td align=right nowrap><font color=#000000>Shift + &lt;</font></td></tr></table></html>",
                ToolbarLabel.fromTooltip("x\n\n( Shortcut: Shift + < )").toRowHtml("A <&> B", 90, "#000000"));
    }
}
