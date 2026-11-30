package AutoDriveEditor.GUI.Config;

import org.junit.Test;

import static org.junit.Assert.*;

public class NodeSizeTest {

    @Test
    public void theSizeIsKeptInRangeAndRoundedToATenth() {
        assertEquals(NodeSize.MIN, NodeSize.clamp(0f), 0);
        assertEquals(NodeSize.MAX, NodeSize.clamp(99f), 0);
        assertEquals(2.3f, NodeSize.clamp(2.34f), 0.0001);
    }

    @Test
    public void aStepIsATenth() {
        assertEquals(2.1f, NodeSize.step(2.0f, +1), 0.0001);
        assertEquals(1.9f, NodeSize.step(2.0f, -1), 0.0001);
        assertEquals(NodeSize.MIN, NodeSize.step(NodeSize.MIN, -1), 0);
        assertEquals(NodeSize.MAX, NodeSize.step(NodeSize.MAX, +1), 0);
    }

    @Test
    public void theSliderWorksInTenths() {
        assertEquals(23, NodeSize.toSlider(2.3f));
        assertEquals(2.3f, NodeSize.fromSlider(23), 0.0001);
        assertEquals(NodeSize.toSlider(NodeSize.MIN), NodeSize.sliderMin());
        assertEquals(NodeSize.toSlider(NodeSize.MAX), NodeSize.sliderMax());
    }
}
