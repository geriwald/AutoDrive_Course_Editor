package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.Help.ControlText.Kind;
import AutoDriveEditor.GUI.Help.ControlText.Token;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class ControlTextTest {

    private static List<String> of(List<Token> tokens, Kind kind) {
        List<String> out = new ArrayList<>();
        for (Token t : tokens) if (t.kind == kind) out.add(t.text);
        return out;
    }

    @Test
    public void keyNamesBecomeKeyCaps() {
        List<Token> t = ControlText.tokens("Hold L-Shift, then press Ctrl + Del or Esc. F1 toggles names.");
        assertEquals(java.util.Arrays.asList("L-Shift", "Ctrl", "Del", "Esc", "F1"), of(t, Kind.KEY));
    }

    @Test
    public void mouseWordsAreMarked() {
        List<Token> t = ControlText.tokens("Left click a node, right drag to pan, use the wheel.");
        assertEquals(java.util.Arrays.asList("Left click", "right drag", "wheel"), of(t, Kind.MOUSE));
    }

    @Test
    public void ordinaryWordsStayPlainAndNothingIsLost() {
        String text = "Shifting the alternative: click Delete marker to remove it.";
        List<Token> t = ControlText.tokens(text);
        StringBuilder sb = new StringBuilder();
        for (Token token : t) sb.append(token.text);
        assertEquals(text, sb.toString());
        // "Shifting" and "alternative" are not keys
        // "Shifting", "alternative" and the Delete marker tool are not keys
        assertTrue(of(t, Kind.KEY).isEmpty());
    }

    @Test
    public void tooltipHtmlStylesControlsButNotTags() {
        String html = ControlText.toHtml("<html>Select hidden nodes: On<br>( Shortcut: <b>Shift + H</b> ) click to turn off</html>");
        assertTrue(html, html.contains("<b>"));
        assertTrue(html, html.contains("<br>"));
        assertTrue(html, html.matches("(?s).*<span[^>]*>Shift</span>.*"));
        assertTrue(html, html.matches("(?s).*<span[^>]*>click</span>.*"));
        assertFalse(html, html.contains("<span style") && html.contains("<<"));
    }

    @Test
    public void plainTooltipsBecomeHtmlOnlyWhenTheyNameAControl() {
        assertEquals("Grid", ControlText.toHtml("Grid"));
        assertTrue(ControlText.toHtml("Press Esc").startsWith("<html>"));
    }

    @Test
    public void iconTokensNameAnEditorIcon() {
        List<Token> t = ControlText.tokens("between Normal {icon:Add_Normal_Connection_Icon} and Secondary");
        assertEquals(java.util.Collections.singletonList("Add_Normal_Connection_Icon"), of(t, Kind.ICON));
    }

    @Test
    public void mouseWordsMapToTheirGlyph() {
        assertEquals(GestureRow.Mouse.LEFT_CLICK, ControlText.mouseFor("Click"));
        assertEquals(GestureRow.Mouse.LEFT_CLICK, ControlText.mouseFor("left click"));
        assertEquals(GestureRow.Mouse.RIGHT_CLICK, ControlText.mouseFor("Right click"));
        assertEquals(GestureRow.Mouse.LEFT_DRAG, ControlText.mouseFor("drag"));
        assertEquals(GestureRow.Mouse.RIGHT_DRAG, ControlText.mouseFor("right drag"));
        assertEquals(GestureRow.Mouse.WHEEL, ControlText.mouseFor("wheel"));
        assertEquals(GestureRow.Mouse.MIDDLE_DRAG, ControlText.mouseFor("middle drag"));
    }
}
