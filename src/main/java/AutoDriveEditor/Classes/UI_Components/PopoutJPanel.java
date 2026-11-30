package AutoDriveEditor.Classes.UI_Components;

import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

@SuppressWarnings("unused")
public class PopoutJPanel extends JPanel {

    private final PopoutJPanel popupPanel;
    private float animationSpeed = 3;
    private Color backgroundColor = null;
    private int borderWidth = 3;
    private Color borderColor = null;
    private int borderRadius = 12;
    private boolean borderOpaque = true;
    private final boolean borderVisible = true;
    private boolean isSticky = false;
    public enum Justification { LEFT, CENTER, RIGHT }
    private Justification justification;
    private Component anchor;

    private Timer animationTimer;
    private int animationDelay = 10;
    private int targetHeight;
    private float currentHeight = 0;
    private boolean isExpanding = true;

    private final JPanel contentPanel;

    private boolean useAbsoluteAnchorX = false;
    private boolean useAbsoluteAnchorY = false;
    private int anchorY = 0;

    public PopoutJPanel() {
        this(null, null, "", Justification.CENTER, true, true);
    }

    public PopoutJPanel(String headerText) {
        this(null, null, headerText, Justification.CENTER, true, true);
    }

    public PopoutJPanel(LayoutManager layout) {
        this(null, layout, "", Justification.CENTER, true, true);
    }

    public PopoutJPanel(Component parentComponent, String headerText) {
        this(parentComponent, null, headerText, Justification.CENTER, true, true);
    }

    public PopoutJPanel(LayoutManager layout, String headerText) {
        this(null, layout, headerText, Justification.CENTER, true, true);
    }

    public PopoutJPanel(LayoutManager layout, String headerText, Justification bHeaderJustify, boolean bUseSeparator) {
        this(null, layout, headerText, bHeaderJustify, bUseSeparator, true);
    }

    public PopoutJPanel(String headerText, Justification bHeaderJustify, boolean bUseSeparator) {
        this(null, null, headerText, bHeaderJustify, bUseSeparator, true);
    }

    public PopoutJPanel(Component parentComponent, LayoutManager layout, String headerText, Justification justify, boolean bUseSeparator, boolean doubleBuffered) {
        setBorder(new PopupBorder());
        popupPanel = this;
        // open in a window of its own, so the docked and floating Help and Legend panels never cover it
        putClientProperty(com.formdev.flatlaf.FlatClientProperties.POPUP_FORCE_HEAVY_WEIGHT, true);
        this.anchor = parentComponent;
        // use the super.setLayout() method to avoid calling the overridden method
        super.setLayout(new MigLayout("insets 5, gap 5"));
        this.justification = justify;
        this.setDoubleBuffered(doubleBuffered);
        this.setOpaque(false);
        this.setVisible(false);

        if (!headerText.isEmpty()) {
            JLabel headerLabel = new JLabel(getLocaleString(headerText));
            // bold title on the left, an accent rule under it (option A)
            headerLabel.setHorizontalAlignment(SwingConstants.LEADING);
            headerLabel.setFont(headerLabel.getFont().deriveFont(Font.BOLD));
            super.add(headerLabel, "growx, wrap");
            if (bUseSeparator) {
                JSeparator rule = new JSeparator();
                Color accent = UIManager.getColor("Component.accentColor");
                if (accent != null) rule.setForeground(accent);
                super.add(rule, "grow, wrap");
            }
        }

        contentPanel = new JPanel(layout);
        super.add(contentPanel);

        animationTimer = new Timer(animationDelay, e -> {
            if (isExpanding) {
                this.revalidate();
                if (currentHeight < targetHeight) {
                    currentHeight += animationSpeed;
                    this.setSize(this.getPreferredSize().width, (int) currentHeight);
                } else {
                    animationTimer.stop();
                }
            } else {
                if (currentHeight > 0) {
                    currentHeight -= animationSpeed;
                    this.setSize(this.getPreferredSize().width, (int) currentHeight);
                } else {
                    animationTimer.stop();
                    this.setVisible(false);
                }
            }
        });

        UIManager.addPropertyChangeListener(evt -> {
            if ("lookAndFeel".equals(evt.getPropertyName())) {
                Timer delayTimer = new Timer(5, e1 -> {
                    Point newPoint = calculateLocation();
                    popupPanel.setSize(popupPanel.getPreferredSize().width, (int) currentHeight);
                    setLocation(newPoint);
                    popupPanel.repaint();
                });
                delayTimer.setRepeats(false);
                delayTimer.start();
            }
        });

        // Add MouseListener to detect clicks outside the panel
        addAncestorListener(new AncestorListener() {
            @Override
            public void ancestorAdded(AncestorEvent event) {
                Window window = SwingUtilities.getWindowAncestor(PopoutJPanel.this);
                // once only: the dropdown moves between the map and its popup window
                if (window != null && !outsideClickListenerAdded) {
                    outsideClickListenerAdded = true;
                    getMapPanel().addMouseListener(new MouseAdapter() {
                        @Override
                        public void mousePressed(MouseEvent e) {
                            // in its own window, any press on the map is outside it
                            if ((popup != null || !popupPanel.contains(e.getPoint())) && !isSticky) {
                                playClosingAnimation();
                            }
                        }
                    });
                }
            }

            @Override
            public void ancestorRemoved(AncestorEvent event) {
                // No action needed
            }

            @Override
            public void ancestorMoved(AncestorEvent event) {
                // No action needed
            }
        });
    }

    public JPanel getContentPanel() {
        return contentPanel;
    }

    @Override
    public Component add(Component comp) {
        contentPanel.add(comp);
        this.setSize(this.getPreferredSize());
        return comp;
    }

    @Override
    public void add(Component comp, Object constraints) {
        contentPanel.add(comp, constraints);
        this.setSize(this.getPreferredSize());
    }

    @Override
    public Component add(Component comp, int index) {
        contentPanel.add(comp, index);
        this.setSize(this.getPreferredSize());
        return comp;
    }

    @Override
    public void add(Component comp, Object constraints, int index) {
        contentPanel.add(comp, constraints, index);
        this.setSize(this.getPreferredSize());
    }

    @Override
    public void setLayout(LayoutManager layout) {
        if (contentPanel != null) contentPanel.setLayout(layout);
    }

    public void playAnimation() {
        if (anchor != null) {
            if (isVisible()) {
                playClosingAnimation();
            } else {
                playOpeningAnimation();
            }
        } else {
            LOG.error("PopupPanel.playAnimation(): Parent component is null. Cannot play animation.");
        }
    }

    // the window the dropdown is shown in, above everything; null while closed or when shown in place
    private Popup popup;
    private boolean outsideClickListenerAdded;

    /** @return where the dropdown opens on screen: just under its button, aligned as set */
    Point screenLocationUnder(Point anchorOnScreen, int anchorHeight, int anchorWidth, int width) {
        int xOffset = justification == Justification.CENTER ? (anchorWidth / 2) - (width / 2)
                : justification == Justification.RIGHT ? anchorWidth - width : 0;
        return new Point(anchorOnScreen.x + xOffset, anchorOnScreen.y + anchorHeight + 2);
    }

    // docked inside the bottom of its anchor (the curve panel on the map) instead of under it
    private boolean dockedAtAnchorBottom;
    private boolean followsAnchor;
    private static final int DOCK_MARGIN = 8;

    /**
     * Docks the panel inside the bottom edge of its anchor, centred, and keeps it there
     * when the anchor or the window is resized or moved.
     */
    public void setDockedAtAnchorBottom(boolean docked) { this.dockedAtAnchorBottom = docked; }

    /**
     * @param anchorOnScreen the anchor's bounds on screen
     * @param workArea the usable screen area (screen bounds minus the taskbar and other insets)
     * @return where a docked panel goes on screen: centred at the bottom of the part of the
     *         anchor that is visible, never past the work area, and never above the visible top
     */
    static Point dockAtBottom(Rectangle anchorOnScreen, Rectangle workArea, Dimension size, int margin) {
        Rectangle visible = anchorOnScreen.intersection(workArea);
        if (visible.isEmpty()) visible = anchorOnScreen;
        int x = visible.x + (visible.width - size.width) / 2;
        x = Math.max(visible.x, Math.min(x, visible.x + visible.width - size.width));
        int y = visible.y + visible.height - size.height - margin;
        y = Math.max(visible.y, y);
        return new Point(x, y);
    }

    // where a floating panel was put on screen; null while it is docked
    private Point floatingLocation;

    /**
     * @return the desired location moved just enough to keep the whole panel inside the area
     *         (the work area of the screen it is on)
     */
    static Point clampToArea(Point desired, Dimension size, Rectangle area) {
        int x = Math.max(area.x, Math.min(desired.x, area.x + area.width - size.width));
        int y = Math.max(area.y, Math.min(desired.y, area.y + area.height - size.height));
        return new Point(x, y);
    }

    private static Rectangle workArea(GraphicsConfiguration gc) {
        Rectangle screen = gc.getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        return new Rectangle(screen.x + insets.left, screen.y + insets.top,
                screen.width - insets.left - insets.right, screen.height - insets.top - insets.bottom);
    }

    // the work area of the screen under the point, or of the anchor's screen
    private Rectangle workAreaAt(Point p) {
        for (GraphicsDevice device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
            GraphicsConfiguration gc = device.getDefaultConfiguration();
            if (gc.getBounds().contains(p)) return workArea(gc);
        }
        return workArea(anchor.getGraphicsConfiguration());
    }

    private Point popupScreenLocation() {
        Point anchorOnScreen = anchor.getLocationOnScreen();
        if (!dockedAtAnchorBottom) {
            return screenLocationUnder(anchorOnScreen, anchor.getHeight(), anchor.getWidth(), getPreferredSize().width);
        }
        if (floatingLocation != null) return clampToArea(floatingLocation, getPreferredSize(), workAreaAt(floatingLocation));
        return dockAtBottom(new Rectangle(anchorOnScreen, anchor.getSize()), workArea(anchor.getGraphicsConfiguration()), getPreferredSize(), DOCK_MARGIN);
    }

    /**
     * Floats a docked panel at a screen location (null docks it back at the bottom of its anchor).
     * A shown panel moves at once.
     */
    public void setFloatingLocation(Point screenLocation) {
        floatingLocation = screenLocation == null ? null : new Point(screenLocation);
        reposition();
    }

    public boolean isFloating() { return floatingLocation != null; }

    /** @return where the shown panel is on screen, or null when it is not shown */
    public Point getScreenLocation() { return (popup != null && isShowing()) ? getLocationOnScreen() : null; }

    /** Moves a floating panel while it is dragged, without re-creating its window. */
    public void dragFloatingTo(Point screenLocation) {
        if (floatingLocation == null || popup == null) return;
        floatingLocation = clampToArea(screenLocation, getSize(), workAreaAt(screenLocation));
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window != null && window != SwingUtilities.getWindowAncestor(anchor)) window.setLocation(floatingLocation);
        else reposition();
    }

    /** A docked panel follows its anchor: re-placed when the map or the window is resized or moved. */
    private void followAnchor() {
        if (followsAnchor || !dockedAtAnchorBottom) return;
        followsAnchor = true;
        ComponentAdapter replace = new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { reposition(); }
            @Override public void componentMoved(ComponentEvent e) { reposition(); }
        };
        anchor.addComponentListener(replace);
        Window window = SwingUtilities.getWindowAncestor(anchor);
        if (window != null) window.addComponentListener(replace);
    }

    /** Places a shown panel again, after its content or its docking changed. */
    public void reposition() {
        if (popup == null || !anchor.isShowing()) return;
        popup.hide();
        Point at = popupScreenLocation();
        popup = PopupFactory.getSharedInstance().getPopup(anchor, this, at.x, at.y);
        popup.show();
    }

    public void playOpeningAnimation() {
        if (anchor != null && anchor.isShowing() && !GraphicsEnvironment.isHeadless()) {
            if (popup != null) popup.hide();
            if (getParent() != null) getParent().remove(this);
            currentHeight = getPreferredSize().height;
            setSize(getPreferredSize());
            setVisible(true);
            Point at = popupScreenLocation();
            popup = PopupFactory.getSharedInstance().getPopup(anchor, this, at.x, at.y);
            popup.show();
            followAnchor();
            return;
        }
        if (animationTimer.isRunning()) animationTimer.stop();
        currentHeight = 0;
        this.setSize(this.getPreferredSize().width, (int) currentHeight);
        this.setVisible(true);

        Point anchorLocation = calculateLocation();
        setLocation(anchorLocation);

        targetHeight = this.getPreferredSize().height;
        isExpanding = true;
        animationTimer.start();
    }

    public void playClosingAnimation() {
        if (popup != null) {
            popup.hide();
            popup = null;
            setVisible(false);
            return;
        }
        if (animationTimer.isRunning()) {
            animationTimer.stop();
        }
        isExpanding = false;
        animationTimer.start();
    }

    private Point calculateLocation() {
        Point anchorLocation = new Point(0, 0);
        int xOffset = 0;
        if (anchor != null) {
            if (anchor.getParent() != null) {
                int locationX = anchor.getParent().getLocation().x + anchor.getLocation().x - this.getParent().getLocation().x;
                int locationY = anchor.getParent().getLocation().y;
                anchorLocation.setLocation(locationX, (useAbsoluteAnchorY) ? anchorY : locationY);
            } else {
                LOG.info("PopupPanel.calculateLocation(): Parent component location not found. Using default location.");
            }

            switch (justification) {
                case LEFT:
                    break;
                case CENTER:
                    xOffset = (anchor.getWidth() / 2) - (this.getPreferredSize().width / 2);
                    break;
                case RIGHT:
                    xOffset = anchor.getWidth() - this.getPreferredSize().width;
                    break;
            }
        } else {
            LOG.error("PopupPanel.calculateLocation(): Parent component is null. Calculating location.");
            return new Point(anchorLocation.x + xOffset, anchorLocation.y);

        }
        return new Point(anchorLocation.x + xOffset, anchorLocation.y);
    }

    //
    // Getters
    //

    public Component getAnchorComponent() {
        return anchor;
    }

    public int getBorderWidth() {
        return borderWidth;
    }

    public float getAnimationSpeed() {
        return animationSpeed;
    }

    public int getAnimationDelay() {
        return animationDelay;
    }

    public Color getBorderColor() {
        return borderColor;
    }

    public Color getBackgroundColor() {
        return backgroundColor;
    }

    public int getBorderRadius() {
        return borderRadius;
    }

    public boolean isBorderOpaque() {
        return borderOpaque;
    }

    public Justification getJustification() {
        return justification;
    }

    public boolean isSticky() {
        return isSticky;
    }

    //
    // Setters
    //

    public void setAnchorComponent(Component parentComponent) {
        this.anchor = parentComponent;
    }

    public void setBorderWidth(int width) { this.borderWidth = width; }

    public void setAnimationSpeed(float speed) { this.animationSpeed = speed; }

    public void setAnimationDelay(int delay) { this.animationDelay = delay; }

    public void setBorderColor(Color color) { this.borderColor = color; }

    public void setBackgroundColor(Color color) {
        this.backgroundColor = color;
        contentPanel.setBackground(color);
    }

    public void setBorderRadius(int radius) { this.borderRadius = radius; }

    public void setBorderOpaque(boolean opaque) { this.borderOpaque = opaque; }

    public void setJustificationX(Justification justify) { this.justification = justify; }

    public void setSticky(boolean isSticky) { this.isSticky = isSticky; }

    public void setAnchorPositionX(int x) {
        useAbsoluteAnchorX = true;
    }

    public void setAnchorPositionY(int y) {
        useAbsoluteAnchorY = true;
        anchorY = y;
    }

    class PopupBorder implements Border {
        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2d = (Graphics2D) g.create();
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double halfWidth = (double) borderWidth / 2;
            Color bgFill = (backgroundColor == null) ? UIManager.getColor("Panel.background") : backgroundColor;
            Color borderFill = (borderColor == null) ? UIManager.getColor("Button.selectedBorderColor") : borderColor;

            Path2D borderPath = new Path2D.Float();
            borderPath.moveTo(x + (halfWidth + borderRadius), y + halfWidth);
            borderPath.quadTo(x + halfWidth, y + halfWidth, x + halfWidth, y + (borderRadius + halfWidth));
            borderPath.lineTo(x + halfWidth, y + (height - borderRadius));
            borderPath.quadTo(x + halfWidth, y + (height - halfWidth), x + (borderRadius - halfWidth), y + (height - halfWidth));
            borderPath.lineTo(x + (width - (borderRadius-halfWidth)), y + (height - halfWidth));
            borderPath.quadTo(x + (width-halfWidth), y + (height-halfWidth), x + (width - halfWidth), y + (height - borderRadius));
            borderPath.lineTo(x + (width - halfWidth), y + (borderRadius + halfWidth));
            borderPath.quadTo(x + (width - halfWidth), y + halfWidth, x + (width - (borderRadius - halfWidth)), y + halfWidth);
            borderPath.closePath();

            g2d.setColor(bgFill);
            g2d.fill(borderPath);

            g2d.setColor(borderFill);
            g2d.setStroke(new BasicStroke(borderWidth, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL));
            g2d.setComposite(AlphaComposite.SrcOver.derive(isBorderOpaque()? 1f : .25f));
            g2d.draw(borderPath);

            g2d.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(0, (borderRadius/8)*3, 0, (borderRadius/4));
        }

        @Override
        public boolean isBorderOpaque() {
            return borderOpaque;
        }
    }
}