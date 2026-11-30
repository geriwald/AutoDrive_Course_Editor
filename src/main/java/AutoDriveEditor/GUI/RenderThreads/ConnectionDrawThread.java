package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.Classes.Util_Classes.ProfileUtil;
import AutoDriveEditor.GUI.ArrowHead;
import AutoDriveEditor.GUI.NodeScreenSize;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.ArrayList;

import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowRenderProfileInfo.bDebugShowRenderProfileInfo;
import static AutoDriveEditor.RoadNetwork.MapNode.isSubprio;
import static AutoDriveEditor.RoadNetwork.MapNode.toggleSubprio;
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
        final boolean endSelected;

        public ConnectionDrawList(Point2D start, Point2D end, Color colour, boolean dual, boolean hidden, boolean endSelected) {
            this.endSelected = endSelected;
            this.startPos = start;
            this.endPos = end;
            this.colour = colour;
            this.isDual = dual;
            this.isHidden = hidden;
        }
    }

    // A link is secondary when it leads into a secondary node, like AutoDrive's route cost
    // (PathCalculation.lua applies its x20 factor when entering a subprio node). Only the
    // subprio bit counts, see MapNode.isSubprio(). A two-way link is drawn as two halves,
    // each coloured by the node it leads into.
    public static Color regularColour(int targetFlag) {
        return isSubprio(targetFlag) ? colourConnectSubprio : colourConnectRegular;
    }

    public static Color dualColour(int targetFlag) {
        return isSubprio(targetFlag) ? colourConnectDualSubprio : colourConnectDual;
    }

    public static Color reverseColour(int targetFlag) {
        return isSubprio(targetFlag) ? colourConnectReverseSubprio : colourConnectReverse;
    }

    /**
     * What the map draws for the link start -> target, or null when it draws nothing for it.
     * A one-way that has a reverse link coming back (crossed) and two reverse links in
     * opposite directions are drawn as two one-way links, so their centred arrows pair up.
     */
    static ConnectionDrawList linkEntry(MapNode start, MapNode target, Point2D startPos, Point2D targetPos, int targetFlag, boolean hidden, boolean endSelected) {
        if (RoadMap.isRegular(start, target) || RoadMap.isCrossedRegular(start, target)) {
            return new ConnectionDrawList(startPos, targetPos, regularColour(targetFlag), false, hidden, endSelected);
        } else if (RoadMap.isDual(start, target)) {
            // each direction draws its own half, coloured by the node it leads into
            return new ConnectionDrawList(startPos, targetPos, dualColour(targetFlag), true, hidden, endSelected);
        } else if (RoadMap.isReverse(start, target) || RoadMap.isCrossedReverse(start, target) || isReverseBothWays(start, target)) {
            return new ConnectionDrawList(startPos, targetPos, reverseColour(targetFlag), false, hidden, endSelected);
        }
        return null;
    }

    private static boolean isReverseBothWays(MapNode start, MapNode target) {
        return start.outgoing.contains(target) && target.outgoing.contains(start)
                && !target.incoming.contains(start) && !start.incoming.contains(target);
    }

    /** The middle of a link, where the half drawn for each direction of a two-way link starts. */
    public static double[] dualHalfStart(double sx, double sy, double ex, double ey) {
        return new double[]{(sx + ex) / 2, (sy + ey) / 2};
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
                    for (MapNode mapNode : visibleNodes) {
                        if (!mapNode.outgoing.isEmpty()) {
                            Point2D nodePos = worldPosToScreenPos(mapNode.x, mapNode.z);
                            for (MapNode outgoing : mapNode.outgoing) {
                                Point2D outPos = worldPosToScreenPos(outgoing.x, outgoing.z);
                                int mapNodeFlag = (mapNode.getPreviewNodeFlagChange())? toggleSubprio(mapNode.flag) : mapNode.flag;
                                int outFlag = (outgoing.getPreviewNodeFlagChange())? toggleSubprio(outgoing.flag) : outgoing.flag;
                                boolean hidden = mapNode.getPreviewConnectionHiddenList().contains(outgoing) != mapNode.isConnectionHidden(outgoing);
                                boolean endSelected = SelectionHighlight.isShownSelected(outgoing.isSelected(), outgoing.getPreviewNodeSelectionChange());
                                if (!mapNode.getIgnoreDrawingConnectionsList().contains(outgoing)) {
                                    ConnectionDrawList entry = linkEntry(mapNode, outgoing, nodePos, outPos, outFlag, hidden, endSelected);
                                    if (entry != null) drawList.add(entry);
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
     * Marks the one-way links whose two nodes are also joined the other way by another
     * one-way link (for example a regular link and a reverse one): their centred arrows
     * are drawn base to base.
     */
    static boolean[] pairedLinks(java.util.List<ConnectionDrawList> links) {
        java.util.Set<String> directed = new java.util.HashSet<>();
        for (ConnectionDrawList link : links) {
            if (!link.isDual) directed.add(key(link.startPos, link.endPos));
        }
        boolean[] paired = new boolean[links.size()];
        for (int i = 0; i < links.size(); i++) {
            ConnectionDrawList link = links.get(i);
            paired[i] = !link.isDual && directed.contains(key(link.endPos, link.startPos));
        }
        return paired;
    }

    private static String key(Point2D from, Point2D to) {
        return Math.round(from.getX()) + "," + Math.round(from.getY()) + ">" + Math.round(to.getX()) + "," + Math.round(to.getY());
    }

    /**
     * Draws the links and their arrowheads; an arrow ending at a selected node stops
     * outside its selection ring. In the centred style, dual links have no arrowhead and
     * one-way links have one in their middle.
     *
     * @return the number of links too short to draw
     */
    public static int drawLinks(Graphics2D g, java.util.List<ConnectionDrawList> links, double nodeSize, double arrowLength, boolean filled, float hiddenAlpha, boolean centred) {
        Graphics2D gTrans = (Graphics2D) g.create();
        double half = nodeSize / 2;
        Polygon p = new Polygon();
        int skipped = 0;
        boolean[] paired = centred ? pairedLinks(links) : null;
        for (int i = 0; i < links.size(); i++) {
            ConnectionDrawList link = links.get(i);
            int sx = (int) link.startPos.getX(), sy = (int) link.startPos.getY(), ex = (int) link.endPos.getX(), ey = (int) link.endPos.getY();
            double distance = Math.hypot(ex - sx, ey - sy);
            if (distance < 1) {
                skipped++;
                continue;
            }
            double ox = half * (sx - ex) / distance, oy = half * (sy - ey) / distance;
            gTrans.setComposite(AlphaComposite.SrcOver.derive(link.isHidden ? hiddenAlpha : 1f));
            gTrans.setColor(link.colour);
            if (link.isDual) {
                // each direction draws the half next to the node it leads into
                double[] mid = dualHalfStart(sx, sy, ex, ey);
                gTrans.drawLine((int) mid[0], (int) mid[1], (int) (ex + ox), (int) (ey + oy));
            } else {
                gTrans.drawLine((int) (sx - ox), (int) (sy - oy), (int) (ex + ox), (int) (ey + oy));
            }
            if (nodeSize < 2.0) continue;
            double[] arrow;
            if (centred) {
                if (link.isDual) continue;
                arrow = ArrowHead.centred(sx, sy, ex, ey, SelectionHighlight.arrowTipRadius(nodeSize, link.endSelected), arrowLength, paired[i]);
            } else {
                arrow = ArrowHead.compute(sx, sy, ex, ey, SelectionHighlight.arrowTipRadius(nodeSize, link.endSelected), arrowLength, link.isDual);
            }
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
        gTrans.dispose();
        return skipped;
    }

    private int drawArrowList(Graphics g, ArrayList<ConnectionDrawThread.ConnectionDrawList> nodeList) {
        if (nodeList.isEmpty()) return 0;
        return drawLinks((Graphics2D) g, nodeList, nodeSizeScaled, NodeScreenSize.arrowBase(nodeSize, zoomLevel) * 0.7,
                bFilledArrows, hiddenNodesTransparencyLevel, bCentredArrows);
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
            // tip just outside the drawn node edge, wings measured from the tip;
            // the centred style puts it in the middle and leaves dual links without one
            double[] arrow = bCentredArrows
                    ? (isDual ? null : ArrowHead.centred(sx, sy, ex, ey, scaledNodeSize * 0.5, arrowBase * 0.7, false))
                    : ArrowHead.compute(sx, sy, ex, ey, scaledNodeSize * 0.5, arrowBase * 0.7, isDual);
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
        if (isDual) {
            // like the map: each direction of a two-way link draws the half it leads into
            double[] mid = dualHalfStart(sx, sy, ex, ey);
            g.drawLine((int) mid[0], (int) mid[1], (int) (ex + offsetX), (int) (ey + offsetY));
        } else {
            g.drawLine((int) (sx - offsetX), (int) (sy - offsetY), (int) (ex + offsetX), (int) (ey + offsetY));
        }
        return true;
    }
}
