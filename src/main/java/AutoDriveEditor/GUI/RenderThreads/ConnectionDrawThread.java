package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.Classes.Util_Classes.ProfileUtil;
import AutoDriveEditor.GUI.ArrowHead;
import AutoDriveEditor.GUI.NodeScreenSize;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.*;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;

import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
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

    public static class ConnectionDrawList {
        final Point2D startPos;
        final Point2D endPos;
        final Color colour;
        final boolean isDual;
        final boolean isHidden;
        final boolean isHighlighted;
        final boolean endSelected;

        public ConnectionDrawList(Point2D start, Point2D end, Color colour, boolean dual, boolean hidden, boolean highlighted, boolean endSelected) {
            this.endSelected = endSelected;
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
                                boolean endSelected = SelectionHighlight.isShownSelected(outgoing.isSelected(), outgoing.getPreviewNodeSelectionChange());
                                boolean highlighted = SelectionHighlight.isHighlightedLink(
                                        SelectionHighlight.isShownSelected(mapNode.isSelected(), mapNode.getPreviewNodeSelectionChange()), endSelected);
                                if (RoadMap.isRegular(mapNode, outgoing)) {
                                    if (!mapNode.getIgnoreDrawingConnectionsList().contains(outgoing)) {
                                        if (mapNodeFlag == NODE_FLAG_SUBPRIO) {
                                            drawList.add(new ConnectionDrawList(nodePos, outPos, colourConnectSubprio, false, hidden, highlighted, endSelected));
                                        } else {
                                            drawList.add(new ConnectionDrawList(nodePos, outPos, colourConnectRegular, false, hidden, highlighted, endSelected));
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
                                        drawList.add(new ConnectionDrawList(nodePos, outPos, colour, true, hidden, highlighted, endSelected));
                                    }
                                } else if (RoadMap.isReverse(mapNode, outgoing) || RoadMap.isCrossedReverse(mapNode, outgoing)) {
                                    if (!mapNode.getIgnoreDrawingConnectionsList().contains(outgoing)) {
                                        if (mapNodeFlag == NODE_FLAG_REGULAR) {
                                            colour = colourConnectReverse;
                                        } else {
                                            colour = colourConnectReverseSubprio;
                                        }
                                        drawList.add(new ConnectionDrawList(nodePos, outPos, colour, false, hidden, highlighted, endSelected));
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

    /**
     * Draws the links in two passes: the casings of the selected links first, then every
     * line and arrowhead, so a casing never covers an arrow, even the one of the other
     * direction of a dual link.
     *
     * @return the number of links too short to draw
     */
    public static int drawLinks(Graphics2D g, java.util.List<ConnectionDrawList> links, double nodeSize, double arrowLength, Color selection, boolean filled, float hiddenAlpha) {
        Graphics2D gTrans = (Graphics2D) g.create();
        double half = nodeSize / 2;
        for (ConnectionDrawList link : links) {
            if (!link.isHighlighted) continue;
            double sx = link.startPos.getX(), sy = link.startPos.getY(), ex = link.endPos.getX(), ey = link.endPos.getY();
            double distance = Math.hypot(ex - sx, ey - sy);
            if (distance < 1) continue;
            double ox = half * (sx - ex) / distance, oy = half * (sy - ey) / distance;
            gTrans.setComposite(AlphaComposite.SrcOver.derive(link.isHidden ? hiddenAlpha : 1f));
            SelectionHighlight.drawLinkCasing(gTrans, new Line2D.Double(sx - ox, sy - oy, ex + ox, ey + oy), nodeSize, selection, link.colour);
        }

        Polygon p = new Polygon();
        int skipped = 0;
        for (ConnectionDrawList link : links) {
            int sx = (int) link.startPos.getX(), sy = (int) link.startPos.getY(), ex = (int) link.endPos.getX(), ey = (int) link.endPos.getY();
            double distance = Math.hypot(ex - sx, ey - sy);
            if (distance < 1) {
                skipped++;
                continue;
            }
            double ox = half * (sx - ex) / distance, oy = half * (sy - ey) / distance;
            gTrans.setComposite(AlphaComposite.SrcOver.derive(link.isHidden ? hiddenAlpha : 1f));
            gTrans.setColor(link.colour);
            gTrans.drawLine((int) (sx - ox), (int) (sy - oy), (int) (ex + ox), (int) (ey + oy));
            if (nodeSize < 2.0) continue;
            double tipRadius = SelectionHighlight.arrowTipRadius(nodeSize, link.endSelected);
            if (link.isHighlighted) {
                // filled and wider than the casing, with a dark edge, so it reads on top of it
                double[] arrow = ArrowHead.compute(sx, sy, ex, ey, tipRadius, arrowLength, link.isDual,
                        SelectionHighlight.highlightedArrowHalfWidth(nodeSize));
                if (arrow == null) continue;
                Path2D head = new Path2D.Double();
                head.moveTo(arrow[0], arrow[1]);
                head.lineTo(arrow[2], arrow[3]);
                head.lineTo(arrow[4], arrow[5]);
                head.closePath();
                gTrans.fill(head);
                Stroke previous = gTrans.getStroke();
                gTrans.setStroke(new BasicStroke(1f));
                gTrans.setColor(new Color(0, 0, 0, 170));
                gTrans.draw(head);
                gTrans.setStroke(previous);
            } else {
                double[] arrow = ArrowHead.compute(sx, sy, ex, ey, tipRadius, arrowLength, link.isDual);
                if (arrow == null) continue;
                if (filled) {
                    p.addPoint((int) arrow[0], (int) arrow[1]);
                    p.addPoint((int) arrow[2], (int) arrow[3]);
                    p.addPoint((int) arrow[4], (int) arrow[5]);
                    gTrans.fillPolygon(p);
                    p.reset();
                } else {
                    gTrans.drawLine((int) arrow[0], (int) arrow[1], (int) arrow[2], (int) arrow[3]);
                    gTrans.drawLine((int) arrow[0], (int) arrow[1], (int) arrow[4], (int) arrow[5]);
                }
            }
        }
        gTrans.dispose();
        return skipped;
    }

    private int drawArrowList(Graphics g, ArrayList<ConnectionDrawThread.ConnectionDrawList> nodeList) {
        if (nodeList.isEmpty()) return 0;
        return drawLinks((Graphics2D) g, nodeList, nodeSizeScaled, NodeScreenSize.arrowBase(nodeSize, zoomLevel) * 0.7,
                colourNodeSelected, bFilledArrows, hiddenNodesTransparencyLevel);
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

        double angleRad = Math.atan2(sy - ey, sx - ex);

        double offsetX = scaledNodeSize * 0.5 * Math.cos(angleRad);
        double offsetY = scaledNodeSize * 0.5 * Math.sin(angleRad);

        if (scaledNodeSize >= 2.0) {
            // tip just outside the drawn node edge, wings measured from the tip
            double[] arrow = ArrowHead.compute(sx, sy, ex, ey, scaledNodeSize * 0.5, arrowBase * 0.7, isDual);
            if (arrow != null) {
                if (filledArrows) {
                    p.addPoint((int) arrow[0], (int) arrow[1]);
                    p.addPoint((int) arrow[2], (int) arrow[3]);
                    p.addPoint((int) arrow[4], (int) arrow[5]);
                    g.fillPolygon(p);
                    p.reset();
                } else {
                    g.drawLine((int) arrow[0], (int) arrow[1], (int) arrow[2], (int) arrow[3]);
                    g.drawLine((int) arrow[0], (int) arrow[1], (int) arrow[4], (int) arrow[5]);
                }
            }
        }
        g.drawLine((int) (sx - offsetX), (int) (sy - offsetY), (int) (ex + offsetX), (int) (ey + offsetY));
        return true;
    }
}
