package AutoDriveEditor.XMLConfig;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RecentLastOpenedTest {

    @Test
    public void parsesTheStoredDate() {
        assertEquals(1_764_510_000_000L, EditorXML.parseLastOpened("1764510000000"));
    }

    @Test
    public void entriesFromOlderVersionsHaveNoDate() {
        assertEquals(0L, EditorXML.parseLastOpened(""));
        assertEquals(0L, EditorXML.parseLastOpened(null));
        assertEquals(0L, EditorXML.parseLastOpened("yesterday"));
    }
}
