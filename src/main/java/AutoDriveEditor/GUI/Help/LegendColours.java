package AutoDriveEditor.GUI.Help;

import java.awt.*;
import java.util.Objects;

import static AutoDriveEditor.XMLConfig.EditorXML.*;

/**
 * Snapshot of the colours chosen in the Colours settings tab, the ones the map renderer uses.
 */
public final class LegendColours {

    public final Color nodeRegular;
    public final Color nodeSubprio;
    public final Color nodeSelected;
    public final Color nodeControl;
    public final Color connectRegular;
    public final Color connectSubprio;
    public final Color connectDual;
    public final Color connectDualSubprio;
    public final Color connectReverse;
    public final Color connectReverseSubprio;
    public final Color connectReverseOneWay;
    public final Color nodeJunction; // null when junction nodes are not shown

    public LegendColours(Color nodeRegular, Color nodeSubprio, Color nodeSelected, Color nodeControl,
                         Color connectRegular, Color connectSubprio, Color connectDual, Color connectDualSubprio,
                         Color connectReverse, Color connectReverseSubprio, Color connectReverseOneWay) {
        this.nodeRegular = nodeRegular;
        this.nodeSubprio = nodeSubprio;
        this.nodeSelected = nodeSelected;
        this.nodeControl = nodeControl;
        this.connectRegular = connectRegular;
        this.connectSubprio = connectSubprio;
        this.connectDual = connectDual;
        this.connectDualSubprio = connectDualSubprio;
        this.connectReverse = connectReverse;
        this.connectReverseSubprio = connectReverseSubprio;
        this.connectReverseOneWay = connectReverseOneWay;
        this.nodeJunction = null;
    }

    private LegendColours(LegendColours c, Color nodeJunction) {
        this.nodeRegular = c.nodeRegular;
        this.nodeSubprio = c.nodeSubprio;
        this.nodeSelected = c.nodeSelected;
        this.nodeControl = c.nodeControl;
        this.connectRegular = c.connectRegular;
        this.connectSubprio = c.connectSubprio;
        this.connectDual = c.connectDual;
        this.connectDualSubprio = c.connectDualSubprio;
        this.connectReverse = c.connectReverse;
        this.connectReverseSubprio = c.connectReverseSubprio;
        this.connectReverseOneWay = c.connectReverseOneWay;
        this.nodeJunction = nodeJunction;
    }

    /** @return these colours plus the junction node colour (null to leave junctions out) */
    public LegendColours withJunction(Color junction) {
        return new LegendColours(this, junction);
    }

    /** @return the colours currently set in the editor settings */
    public static LegendColours fromEditorSettings() {
        return new LegendColours(colourNodeRegular, colourNodeSubprio, colourNodeSelected, colourNodeControl,
                colourConnectRegular, colourConnectSubprio, colourConnectDual, colourConnectDualSubprio,
                colourConnectReverse, colourConnectReverseSubprio, colourConnectReverseOneWay).withJunction(bShowJunctionNodes ? colourNodeJunction : null);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LegendColours)) return false;
        LegendColours c = (LegendColours) o;
        return Objects.equals(nodeRegular, c.nodeRegular) && Objects.equals(nodeSubprio, c.nodeSubprio)
                && Objects.equals(nodeSelected, c.nodeSelected) && Objects.equals(nodeControl, c.nodeControl)
                && Objects.equals(connectRegular, c.connectRegular) && Objects.equals(connectSubprio, c.connectSubprio)
                && Objects.equals(connectDual, c.connectDual) && Objects.equals(connectDualSubprio, c.connectDualSubprio)
                && Objects.equals(connectReverse, c.connectReverse) && Objects.equals(connectReverseSubprio, c.connectReverseSubprio)
                && Objects.equals(connectReverseOneWay, c.connectReverseOneWay) && Objects.equals(nodeJunction, c.nodeJunction);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nodeRegular, nodeSubprio, nodeSelected, nodeControl, connectRegular, connectSubprio,
                connectDual, connectDualSubprio, connectReverse, connectReverseSubprio, connectReverseOneWay, nodeJunction);
    }
}
