package AutoDriveEditor.GUI.Help;

import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class ToolGuidesTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    @Test
    public void everyGuideHasItsTexts() {
        for (ToolGuides.Guide g : ToolGuides.all()) {
            assertTrue("missing " + g.whatKey, EN.containsKey(g.whatKey));
            assertTrue("missing " + g.stepsKey, EN.containsKey(g.stepsKey));
        }
    }

    @Test
    public void theNodeToolsHaveAGuide() {
        for (String id : new String[]{"MoveNodeButton", "NormalConnectionButton", "AddPrimaryNodeButton",
                "DeleteNodeButton", "HorizontalAlignButton", "AddMarkerButton"}) {
            assertNotNull(id, ToolGuides.forButton(id));
        }
    }

    @Test
    public void theCycleToolHasAGuideAndTheGameGesture() {
        assertNotNull(ToolGuides.forButton("CycleConnectionTypeButton"));
        assertEquals(ToolGuides.gameRows("FlipDirectionButton"), ToolGuides.gameRows("CycleConnectionTypeButton"));
    }

    @Test
    public void unknownToolsHaveNoGuide() {
        assertNull(ToolGuides.forButton("NoSuchButton"));
        assertNull(ToolGuides.forButton(null));
    }

    @Test
    public void stepsFillInTheSelectionGesture() {
        List<String> lines = ToolGuides.lines("1. Select nodes: {select}.\n\n2. Click one.", "right drag");
        assertEquals(Arrays.asList("1. Select nodes: right drag.", "2. Click one."), lines);
    }

    @Test
    public void tooltipFallbackDropsTheHtml() {
        assertEquals(Arrays.asList("Move nodes", "( Shortcut: M )"),
                ToolGuides.tooltipLines("<html>Move nodes<br>( Shortcut: <b>M</b> )</html>"));
    }

    @Test
    public void selectPhraseExists() {
        assertTrue(EN.containsKey(MouseControls.areaSelectPhraseKey(false)));
        assertTrue(EN.containsKey(MouseControls.areaSelectPhraseKey(true)));
    }
}
