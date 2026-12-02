package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Help.MouseControls;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Test;

import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.*;

/**
 * The right drag row, shared by every tool and the mouse summary, tells that a node dropped on
 * another merges. It is a line of that row: a list shows each glyph once (GestureListsTest).
 */
public class DragMergeControlsTest {

    private static final String LINE = "Drop a node on another to merge them (Alt keeps it free).";
    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    @Test
    public void theMoveRowTellsThatADropMerges() {
        boolean middle = EditorXML.bMiddleMouseMove;
        try {
            for (boolean m : new boolean[]{false, true}) {
                EditorXML.bMiddleMouseMove = m;
                String key = ToolControls.moveRow().meaningKey;
                assertTrue(key, EN.getString(key).contains(LINE));
                assertTrue(MouseControls.rows(m).stream().anyMatch(r -> r.meaningKey.equals(key)));
            }
        } finally {
            EditorXML.bMiddleMouseMove = middle;
        }
    }
}
