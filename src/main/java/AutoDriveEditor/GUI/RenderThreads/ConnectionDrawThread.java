package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.Classes.Util_Classes.ProfileUtil;
import AutoDriveEditor.GUI.NodeScreenSize;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.*;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;

import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.Classes.Util_Classes.MathUtils.normalizeAngle;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowRenderProfileInfo.bDebugShowRenderProfileInfo;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

public class ConnectionDrawThread implements Runnable{

    // The connection drawing thread finishes last in almost all cases, so we keep this as small as possible
    // we only draw the connections in the visible area (plus some extra padding) so we don't see the
    // connections clipping.

    private static ArrayList<MapNode> visibleNodes;

    private static volatile boolean isStopped = false;
    private final ArrayList<ConnectionDrawList> drawList = new ArrayList<>();

    public static final ProfileUtil connectionComputeTimer = new ProfileUtil();
    public static final ProfileUtil connectionDrawTimer = new ProfileUtil();

    public static int connectionDrawTotal;
    public static int skippedConnections;

    private static class ConnectionDrawList {
        final Point2D startPos;
        final Point2D endPos;
        final Color colour;
        final boolean isDual;
        final boolean isHidden;
        final boolean isHighlighted;

        public ConnectionDrawList(Point2D start, Point2D end, Color colour, boolean dual, boolean hidden, boolean highlighted) {
            this.startPos = start;
            this.endPos = end;
            this.colour = colour;
            this.isDual = dual;
            this.isHidden = hidden;
            this.isHighlighted = highlighted;
        }
    }

    public static void setVisibleNodes(ArrayList<MapNode> nodeList) {
        visibleNodes = nodeList;
    }


    public static void stop() {
        LOG.info("Stopping ConnectionDraw Thread");
        isStopped = true;
    }

    @Override
    public synchronized void run() {

        LOG.info("Starting ConnectionDraw Thread");

        while ( !isStopped ) {

            try {
                drawList.clear();
                this.wait();
            } catch (InterruptedException e) {
                if (isStopped) {
                    LOG.info("ConnectionDraw Thread exiting");
                    return;
                }

                if (bDebugShowRenderProfileInfo) {
                    connectionDrawTimer.resetTimer();
                    connectionComputeTimer.resetTimer();
                    connectionComputeTimer.startTimer();
                }

                if (renderGraphics != null && pdaImage != null) {
                    Color colour;
                    for (MapNode mapNode : visibleNodes) {
                        if (!mapNode.outgoing.isEmpty()) {
                            Point2D nodePos = worldPosToScreenPos(mapNode.x, mapNode.z);
                            for (MapNode outgoing : mapNode.outgoing) {
                                Point2D outPos = worldPosToScreenPos(outgoing.x, outgoing.z);
                                int mapNodeFlag = (mapNode.getPreviewNodeFlagChange())? 1 - mapNode.flag : mapNode.flag;
                                int outFlag = (outgoing.getPreviewNodeFlagChange())? 1 - outgoing.flag : outgoing.flag;
                                boolean hidden = mapNode.getPreviewConnectionHiddenList().contains(outgoing) != mapNode.isConnectionHidden(outgoing);
                                boolean highlighted = SelectionHighlight.isHighlightedLink(
                                        SelectionHighlight.isShownSelected(mapNode.isSelected(), mapNode.getPreviewNodeSelectionChange()),
                                        SelectionHighlight.isShownSelected(outgoing.isSelected(), outgoing.getPreviewNodeSelectionChange()));
                                if (RoadMap.isRegular(mapNode, outgoing)) {
                                    if (!mapNode.getIgnoreDrawingConnectionsList().contains(outgoing)) {
                                        if (mapNodeFlag == NODE_FLAG_SUBPRIO) {
                                            drawList.add(new ConnectionDrawList(nodePos, outPos, colourConnectSubprio, false, hidden, highlighted));
                                        } else {
                                            drawList.add(new ConnectionDrawList(nodePos, outPos, colourConnectRegular, false, hidden, highlighted));
                                        }
                                    }
                                } else if (RoadMap.isDual(mapNode, outgoing)) {
                                    if (!mapNode.getIgnoreDrawingConnectionsList().contains(outgoing)) {
                                        // for node type preview, if either node is subprio draw both arrows the correct colour
                                        if (mapNodeFlag == NODE_FLAG_REGULAR && outFlag == NODE_FLAG_REGULAR) {
                                            colour = colourConnectDual;
                                        } else {
                                            colour = colourConnectDualSubprio;
                                        }
                                        drawList.add(new ConnectionDrawList(nodePos, outPos, colour, true, hidden, highlighted));
                                    }
                                } else if (RoadMap.isReverse(mapNode, outgoing) || RoadMap.isCrossedReverse(mapNode, outgoing)) {
                                    if (!mapNode.getIgnoreDrawingConnectionsList().contains(outgoing)) {
                                        if (mapNodeFlag == NODE_FLAG_REGULAR) {
                                            colour = colourConnectReverse;
                                        } else {
                                            colour = colourConnectReverseSubprio;
                                        }
                                        drawList.add(new ConnectionDrawList(nodePos, outPos, colour, false, hidden, highlighted));
                                    }
                                }
                            }
                        }
//                        if (!mapNode.connections.isEmpty()) {
//                            Point2D nodePos = mapNode.getScreenPosition2D();
//                            for (Connection connection : mapNode.connections) {
//                                Point2D outPos = connection.getEndNodeScreenPos();
//                                drawList.add(new ConnectionDrawList(nodePos, outPos, connection.getColor(), false, false));
//                            }
//                        }

                    }



                    if (bDebugShowRenderProfileInfo) connectionComputeTimer.stopTimer();
                    drawLock.lock();
                    try {
                        if (bDebugShowRenderProfileInfo) connectionDrawTimer.startTimer();
                        skippedConnections = drawArrowList(renderGraphics, drawList);
                        if (bDebugShowRenderProfileInfo) connectionDrawTimer.stopTimer();
                    } finally {
                        drawLock.unlock();
                    }
                }
                connectionDrawTotal = drawList.size();
                threadCountLatch.countDown();
                drawOrderLatch.countDown();
            }
        }
    }

    private int drawArrowList(Graphics g, ArrayList<ConnectionDrawThread.ConnectionDrawList> nodeList) {
        if (nodeList.isEmpty()) return 0;

        Graphics2D gTrans = (Graphics2D) g.create();
        Polygon p = new Polygon();
        int skipped = 0;

        for (ConnectionDrawThread.ConnectionDrawList mapNode : nodeList) {
            gTrans.setComposite(AlphaComposite.SrcOver.derive(mapNode.isHidden ? hiddenNodesTransparencyLevel : 1f));
            gTrans.setColor(mapNode.colour);
            // drawn first so the arrows and the line stay on top of it
            if (mapNode.isHighlighted) {
                double angle = Math.atan2(mapNode.startPos.getY() - mapNode.endPos.getY(), mapNode.startPos.getX() - mapNode.endPos.getX());
                double ox = nodeSizeScaledHalf * Math.cos(angle), oy = nodeSizeScaledHalf * Math.sin(angle);
                SelectionHighlight.drawLinkCasing(gTrans, new Line2D.Double(mapNode.startPos.getX() - ox, mapNode.startPos.getY() - oy,
                        mapNode.endPos.getX() + ox, mapNode.endPos.getY() + oy), nodeSizeScaled, colourNodeSelected);
            }
            if (!drawConnection(gTrans, p, (int) mapNode.startPos.getX(), (int) mapNode.startPos.getY(),
                    (int) mapNode.endPos.getX(), (int) mapNode.endPos.getY(), mapNode.isDual,
                    nodeSizeScaled, NodeScreenSize.arrowBase(nodeSize, zoomLevel), bFilledArrows)) {
                skipped++;
            }
        }
        return skipped;
    }

    /**
     * Draws one connection line and its arrowhead at the end node, exactly as the map does.
     * The Controls &amp; Legend panel calls it too, so its arrows match the map.
     *
     * @param g graphics with the colour and composite already set
     * @param p scratch polygon, reset after use
     * @param scaledNodeSize node diameter on screen, in pixels
     * @param arrowBase base arrow length before scaling (the map passes the capped NodeScreenSize.arrowBase)
     * @return false when the two nodes are too close to draw anything
     */
    public static boolean drawConnection(Graphics2D g, Polygon p, int sx, int sy, int ex, int ey, boolean isDual,
                                         double scaledNodeSize, double arrowBase, boolean filledArrows) {
        double maxDistance = Math.hypot(ex - sx, ey - sy);
        if (maxDistance < 1) return false;

        double arrowLeftAngle = Math.toRadians(-20);
        double arrowRightAngle = Math.toRadians(20);

        double angleRad = Math.atan2(sy - ey, sx - ex);

        double offsetX = scaledNodeSize * 0.5 * Math.cos(angleRad);
        double offsetY = scaledNodeSize * 0.5 * Math.sin(angleRad);

        if (scaledNodeSize >= 2.0) {
            double lineLength = maxDistance - scaledNodeSize;
            int diff = 0;

            if (isDual) {
                if (lineLength <= scaledNodeSize * 2) {
                    diff = (int) ((scaledNodeSize * 2) - lineLength) / 2;
                }
            } else {
                if (lineLength <= scaledNodeSize) {
                    diff = (int) (scaledNodeSize - lineLength);
                }
            }

            if (maxDistance >= scaledNodeSize) {

                double adjustedArrowLength = (arrowBase * 0.7) - (diff / 1.15);

                double normalizedAngleRad = normalizeAngle(angleRad + arrowLeftAngle);
                int arrowLeftX = (int) (ex + Math.cos(normalizedAngleRad) * adjustedArrowLength);
                int arrowLeftY = (int) (ey + Math.sin(normalizedAngleRad) * adjustedArrowLength);

                double normalizedAngleRad2 = normalizeAngle(angleRad + arrowRightAngle);
                int arrowRightX = (int) (ex + Math.cos(normalizedAngleRad2) * adjustedArrowLength);
                int arrowRightY = (int) (ey + Math.sin(normalizedAngleRad2) * adjustedArrowLength);

                if (filledArrows) {
                    p.addPoint((int) (ex + offsetX), (int) (ey + offsetY));
                    p.addPoint(arrowLeftX, arrowLeftY);
                    p.addPoint(arrowRightX, arrowRightY);
                    g.fillPolygon(p);
                    p.reset();
                } else {
                    g.drawLine((int) (ex + offsetX), (int) (ey + offsetY), arrowLeftX, arrowLeftY);
                    g.drawLine((int) (ex + offsetX), (int) (ey + offsetY), arrowRightX, arrowRightY);
                }
            }
        }
        g.drawLine((int) (sx - offsetX), (int) (sy - offsetY), (int) (ex + offsetX), (int) (ey + offsetY));
        return true;
    }
}
