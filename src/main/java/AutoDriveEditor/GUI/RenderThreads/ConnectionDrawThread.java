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
                                if (RoadMap.isRegular(mapNode, outgoing)) {
                                    if (!mapNode.getIgnoreDrawingConnectionsList().contains(outgoing)) {
                                        if (mapNodeFlag == NODE_FLAG_SUBPRIO) {
                                            drawList.add(new ConnectionDrawList(nodePos, outPos, colourConnectSubprio, false, hidden, endSelected));
                                        } else {
                                            drawList.add(new ConnectionDrawList(nodePos, outPos, colourConnectRegular, false, hidden, endSelected));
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
                                        drawList.add(new ConnectionDrawList(nodePos, outPos, colour, true, hidden, endSelected));
                                    }
                                } else if (RoadMap.isReverse(mapNode, outgoing) || RoadMap.isCrossedReverse(mapNode, outgoing)) {
                                    if (!mapNode.getIgnoreDrawingConnectionsList().contains(outgoing)) {
                                        if (mapNodeFlag == NODE_FLAG_REGULAR) {
                                            colour = colourConnectReverse;
                                        } else {
                                            colour = colourConnectReverseSubprio;
                                        }
                                        drawList.add(new ConnectionDrawList(nodePos, outPos, colour, false, hidden, endSelected));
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
            gTrans.drawLine((int) (sx - ox), (int) (sy - oy), (int) (ex + ox), (int) (ey + oy));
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
}
