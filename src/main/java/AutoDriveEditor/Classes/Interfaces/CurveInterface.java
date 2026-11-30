package AutoDriveEditor.Classes.Interfaces;

import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;

/**
 * Interface defining the methods required for curve manipulation and interaction.
 */

public interface CurveInterface {

    //
    // Mouse interaction methods
    //

    void mouseClicked(MouseEvent e);
    void mousePressed(MouseEvent e);
    void mouseReleased(MouseEvent e);
    void mouseDragged(MouseEvent e);
    void mouseMoved(MouseEvent e);
    void mouseWheelMoved(MouseWheelEvent e);

    //
    // Curve specific methods
    //

    void initCurve();

    void moveControlNodeBy(MapNode node, double diffX, double diffY, boolean applyScaling);

    /**
     * Moves a control point that the user drags directly with the mouse.
     *
     * @param node the control point
     * @param diffX world X distance between the point and where the mouse wants it
     * @param diffZ world Z distance between the point and where the mouse wants it
     * @param mouseX screen X of the mouse, for handles that follow the mouse angle (rotation)
     * @param mouseY screen Y of the mouse
     */
    void dragControlPoint(MapNode node, double diffX, double diffZ, int mouseX, int mouseY);
    void updateCurve();
    void cancelCurve();
    void commitCurve();
    void swapCurveDirection();

    //
    // Getters
    //

    boolean isControlNode(MapNode node);
    boolean isCurveAnchorNode(MapNode node);
    ArrayList<MapNode> getActiveControlPoints();
    MapNode getControlPointAtScreenPosition(int x, int y);
    int getNumCurrentControlPoints();
    int getNumInterpolations();

    /** @return the turn AutoDrive sees at each node of the curve, start and end nodes included, in degrees */
    double[] getTurnDegrees();
    Connection.ConnectionType getCurveType();
    int getRotationAngle(MapNode node);
    int getCurvePriority();
    int getMinControlPoints();
    int getMaxControlPoints();
    ArrayList<MapNode> getNodes();

    //
    // Setters
    //

    void setCurvePriority(int nodeType);
    void setCurveType(Connection.ConnectionType type);
    void setNumCurrentControlPoints(int value);

    //
    // Rendering
    //

    void drawToScreen(Graphics g);

}
