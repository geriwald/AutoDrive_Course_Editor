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
    public void theFormerAddSecondaryToolSharesTheAddNodeGuide() {
        assertSame(ToolGuides.forButton("AddPrimaryNodeButton"), ToolGuides.forButton("AddSecondaryNodeButton"));
        assertEquals(3, ToolGuides.gameRows("AddPrimaryNodeButton").size());
    }

    @Test
    public void theCutToolHasAGuideForBothModes() {
        assertNotNull(ToolGuides.forButton("CutLinkButton"));
        assertTrue(EN.containsKey("help_tool_CutLinkButton_game_steps"));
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

    @Test
    public void everyIconAndFigureTheGuidesNameExists() {
        new AutoDriveEditor.Managers.IconManager();
        java.util.regex.Pattern icon = java.util.regex.Pattern.compile("\\{icon:([A-Za-z_]+)\\}");
        java.util.regex.Pattern figure = java.util.regex.Pattern.compile("\\{figure:([a-z_]+)\\}");
        for (ToolGuides.Guide g : ToolGuides.all()) {
            String steps = EN.getString(g.stepsKey);
            java.util.regex.Matcher m = icon.matcher(steps);
            while (m.find()) assertNotNull(g.stepsKey + " icon " + m.group(1), AutoDriveEditor.Managers.IconManager.getSVGIcon(m.group(1)));
            m = figure.matcher(steps);
            while (m.find()) assertTrue(g.stepsKey + " figure " + m.group(1), Figures.NAMES.contains(m.group(1)));
        }
    }

    @Test
    public void theConnectToolsShowTheLinePreview() {
        for (String id : new String[]{"NormalConnectionButton", "DualConnectionButton", "ReverseConnectionButton"}) {
            String steps = EN.getString("help_tool_" + id + "_steps");
            assertTrue(id, steps.contains("{figure:line_preview}"));
            // the Normal / Secondary switch is the mode line under the header now, not a step
            assertFalse(id, steps.contains("Right click the tool button"));
            assertTrue(id, steps.contains("Settings"));
        }
    }
}
