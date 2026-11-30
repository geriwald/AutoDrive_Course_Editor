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
    public void htmlPutsTheShortcutOnItsOwnLine() {
        assertEquals("<html><div style='text-align:center;width:70px'>Move nodes<br><b>M</b></div></html>",
                ToolbarLabel.fromTooltip("Move nodes\n\n( Shortcut: M )").toHtml(70));
    }

    @Test
    public void htmlWithoutShortcutHasOneBlock() {
        assertEquals("<html><div style='text-align:center;width:70px'>Show/Hide nodes</div></html>",
                ToolbarLabel.fromTooltip("Show/Hide nodes").toHtml(70));
    }

    @Test
    public void htmlEscapesSpecialCharacters() {
        assertEquals("<html><div style='text-align:center;width:50px'>A &lt;&amp;&gt; B</div></html>",
                ToolbarLabel.fromTooltip("A <&> B").toHtml(50));
    }
}
