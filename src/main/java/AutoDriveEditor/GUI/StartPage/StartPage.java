package AutoDriveEditor.GUI.StartPage;

import AutoDriveEditor.GUI.Menus.FileMenu.OpenConfigMenu;
import AutoDriveEditor.GUI.Menus.FileMenu.RecentFilesMenu;
import AutoDriveEditor.GUI.Menus.FileMenu.RecentFilesMenu.RecentEntry;
import AutoDriveEditor.XMLConfig.EditorXML;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static AutoDriveEditor.Classes.Util_Classes.FileUtils.getCurrentLocation;
import static AutoDriveEditor.GUI.MapPanel.CONFIG_ROUTEMANAGER;
import static AutoDriveEditor.GUI.Menus.FileMenu.RecentFilesMenu.recentFilesList;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * Full page shown over the map panel while no config is loaded: one card per recent
 * config with its map thumbnail, plus a card to open another config.
 */
public class StartPage extends JPanel implements Scrollable {

    private static final int CARD_WIDTH = 220;
    private static final int THUMB_HEIGHT = 150;
    private static final int CARD_HEIGHT = THUMB_HEIGHT + 84;
    private static final int GAP = 20;
    private static final int MAX_COLUMNS = 4;
    private static final int PAGE_PADDING = 32;
    private static final int ARC = 14;
    private static final int CLOSE_SIZE = 22;
    // thumbnails are decoded square at this size, then cropped to the card's thumb area
    private static final int THUMB_SOURCE_SIZE = 2 * CARD_WIDTH;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final ExecutorService THUMBNAIL_LOADER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "StartPage Thumbnails");
        t.setDaemon(true);
        return t;
    });

    private static StartPage startPage;
    private static JScrollPane startPageScroll;

    private final String baseLocation;
    private final ThumbnailCache thumbnails = new ThumbnailCache(THUMB_SOURCE_SIZE);
    private final List<Future<?>> pendingThumbnails = new ArrayList<>();
    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private static Supplier<JComponent> footerFactory;
    private JComponent footer;
    private WhatsNewBanner banner;

    /** Optional component shown under the cards, as wide as the grid. Built again on each refresh. */
    public static void setFooterFactory(Supplier<JComponent> factory) {
        footerFactory = factory;
        if (startPage != null) SwingUtilities.invokeLater(startPage::refresh);
    }

    /** Shows or hides the What's new banner, remembered in the editor settings. */
    public static void setShowWhatsNew(boolean show) {
        EditorXML.bShowWhatsNew = show;
        if (startPage != null) SwingUtilities.invokeLater(startPage::refresh);
    }

    /** Adds the start page on top of the map panel, visible until a config is loaded. */
    public static void install(JLayeredPane mapPanel, boolean configLoaded) {
        startPage = new StartPage(getCurrentLocation());
        startPageScroll = startPage.wrapInScrollPane();
        mapPanel.add(startPageScroll, JLayeredPane.PALETTE_LAYER);
        mapPanel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                startPageScroll.setBounds(0, 0, mapPanel.getWidth(), mapPanel.getHeight());
                startPageScroll.revalidate();
            }
        });
        startPageScroll.setBounds(0, 0, mapPanel.getWidth(), mapPanel.getHeight());
        RecentFilesMenu.setRecentFilesChangedListener(() -> SwingUtilities.invokeLater(startPage::refresh));
        setConfigLoaded(configLoaded);
    }

    /** Hides the page once a config is loaded and shows it again when none is. */
    public static void setConfigLoaded(boolean loaded) {
        if (startPageScroll == null) return;
        Runnable update = () -> {
            if (!loaded && !startPageScroll.isVisible()) startPage.refresh();
            startPageScroll.setVisible(!loaded);
        };
        if (SwingUtilities.isEventDispatchThread()) update.run(); else SwingUtilities.invokeLater(update);
    }

    public StartPage(String baseLocation) {
        this.baseLocation = baseLocation;
        setLayout(new StartPageLayout());
        setBackground(colour("Panel.background", new Color(0xF2F2F2)));
        setOpaque(true);
        Font base = UIManager.getFont("Label.font");
        if (base == null) base = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        titleLabel.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 9f));
        subtitleLabel.setFont(base.deriveFont(base.getSize2D() + 1f));
        subtitleLabel.setForeground(secondaryText());
        // keep clicks on the empty page away from the map panel underneath
        addMouseListener(new MouseAdapter() {});
        refresh();
    }

    public JScrollPane wrapInScrollPane() {
        JScrollPane scroll = new JScrollPane(this, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(getBackground());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        return scroll;
    }

    /** Rebuilds the cards from the recent files list. */
    public void refresh() {
        removeAll();
        titleLabel.setText(getLocaleString("startpage_title"));
        subtitleLabel.setText(getLocaleString(recentFilesList.isEmpty() ? "startpage_subtitle_empty" : "startpage_subtitle"));
        add(titleLabel);
        add(subtitleLabel);
        for (RecentEntry entry : new ArrayList<>(recentFilesList)) {
            RecentCard card = new RecentCard(RecentConfigCard.from(entry));
            add(card);
            loadThumbnail(card);
        }
        add(new OpenCard());
        banner = EditorXML.bShowWhatsNew ? new WhatsNewBanner(() -> {
            EditorXML.bShowWhatsNew = false;
            refresh();
        }) : null;
        if (banner != null) add(banner);
        footer = footerFactory != null ? footerFactory.get() : null;
        if (footer != null) add(footer);
        revalidate();
        repaint();
    }

    /** Waits for the queued thumbnails, for headless renders. */
    public void awaitThumbnails(long timeoutMillis) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        for (Future<?> f : new ArrayList<>(pendingThumbnails)) {
            f.get(Math.max(1, deadline - System.currentTimeMillis()), TimeUnit.MILLISECONDS);
        }
    }

    private void loadThumbnail(RecentCard card) {
        File image = ThumbnailCache.mapImageFile(baseLocation, card.model.getMapName());
        if (image == null || !image.isFile()) return;
        pendingThumbnails.removeIf(Future::isDone);
        pendingThumbnails.add(THUMBNAIL_LOADER.submit(() -> {
            BufferedImage thumb = thumbnails.load(image);
            card.thumbnail = thumb;
            SwingUtilities.invokeLater(card::repaint);
        }));
    }

    //
    // Scrollable: track the viewport width so the grid wraps instead of scrolling sideways
    //

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - 24; }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() {
        return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
    }

    /**
     * Centres the title and a grid of fixed size cards, at most four per row, with the What's new
     * banner under them, wider than the grid when the page allows; the title and the grid start
     * at the banner's left edge.
     */
    private class StartPageLayout implements LayoutManager {

        private int columns(int width, int cards) {
            int fit = (width - 2 * PAGE_PADDING + GAP) / (CARD_WIDTH + GAP);
            return Math.max(1, Math.min(Math.min(MAX_COLUMNS, cards), fit));
        }

        private int headerHeight(Container parent) {
            return parent.getComponent(0).getPreferredSize().height + 4
                    + parent.getComponent(1).getPreferredSize().height + 24;
        }

        private int cardCount(Container parent) {
            return parent.getComponentCount() - 2 - (footer != null ? 1 : 0) - (banner != null ? 1 : 0);
        }

        private int gridWidth(int cols) {
            return cols * (CARD_WIDTH + GAP) - GAP;
        }

        private int bannerWidth(int width) {
            return banner != null ? Math.max(CARD_WIDTH, Math.min(WhatsNewBanner.MAX_WIDTH, width - 2 * PAGE_PADDING)) : 0;
        }

        private int bannerHeight(int width) {
            return banner != null ? GAP + 8 + banner.preferredHeight(bannerWidth(width)) : 0;
        }

        private int footerHeight() {
            return footer != null ? GAP + 8 + footer.getPreferredSize().height : 0;
        }

        private int contentHeight(Container parent, int cols, int width) {
            int cards = cardCount(parent);
            int rows = (cards + cols - 1) / cols;
            return headerHeight(parent) + rows * CARD_HEIGHT + (rows - 1) * GAP + bannerHeight(width) + footerHeight();
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            int width = parent.getWidth() > 0 ? parent.getWidth() : MAX_COLUMNS * (CARD_WIDTH + GAP) + 2 * PAGE_PADDING;
            int cols = columns(width, cardCount(parent));
            int content = Math.max(gridWidth(cols), bannerWidth(width));
            return new Dimension(content + 2 * PAGE_PADDING, contentHeight(parent, cols, width) + 2 * PAGE_PADDING);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(CARD_WIDTH + 2 * PAGE_PADDING, CARD_HEIGHT + 2 * PAGE_PADDING);
        }

        @Override
        public void layoutContainer(Container parent) {
            int cards = cardCount(parent);
            int cols = columns(parent.getWidth(), cards);
            int width = parent.getWidth();
            int gridWidth = Math.max(gridWidth(cols), bannerWidth(width));
            int x0 = Math.max(PAGE_PADDING, (width - gridWidth) / 2);
            // sit slightly above the true centre, which reads as centred
            int y0 = Math.max(PAGE_PADDING, (parent.getHeight() - contentHeight(parent, cols, width)) * 2 / 5);

            Component title = parent.getComponent(0);
            Component subtitle = parent.getComponent(1);
            Dimension t = title.getPreferredSize();
            Dimension s = subtitle.getPreferredSize();
            title.setBounds(x0, y0, Math.max(gridWidth, t.width), t.height);
            subtitle.setBounds(x0, y0 + t.height + 4, Math.max(gridWidth, s.width), s.height);

            int top = y0 + headerHeight(parent);
            for (int i = 0; i < cards; i++) {
                int col = i % cols;
                int row = i / cols;
                parent.getComponent(i + 2).setBounds(x0 + col * (CARD_WIDTH + GAP), top + row * (CARD_HEIGHT + GAP), CARD_WIDTH, CARD_HEIGHT);
            }
            int rows = (cards + cols - 1) / cols;
            int below = top + rows * CARD_HEIGHT + (rows - 1) * GAP;
            if (banner != null) {
                int bw = bannerWidth(width);
                banner.setBounds(x0, below + GAP + 8, bw, banner.preferredHeight(bw));
                below += bannerHeight(width);
            }
            if (footer != null) {
                footer.setBounds(x0, below + GAP + 8, gridWidth, footer.getPreferredSize().height);
            }
        }

        @Override public void addLayoutComponent(String name, Component comp) {}
        @Override public void removeLayoutComponent(Component comp) {}
    }

    //
    // Cards
    //

    private abstract static class BaseCard extends JComponent {
        boolean hover;

        BaseCard() {
            setOpaque(false);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; onMouseMoved(null); repaint(); }
                @Override public void mouseClicked(MouseEvent e) { if (SwingUtilities.isLeftMouseButton(e)) onClick(e.getPoint()); }
            });
            addMouseMotionListener(new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) { onMouseMoved(e.getPoint()); }
            });
        }

        abstract void onClick(Point p);
        void onMouseMoved(Point p) {}

        Graphics2D prepare(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            return g2;
        }

        Shape cardShape() {
            return new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, ARC, ARC);
        }
    }

    private class RecentCard extends BaseCard {
        final RecentConfigCard model;
        volatile BufferedImage thumbnail;
        boolean hoverClose;

        RecentCard(RecentConfigCard model) {
            this.model = model;
            String tip = shortenPath(model.getPath());
            setToolTipText(model.isMissing() ? getLocaleString("startpage_not_found") + ": " + tip : tip);
            setCursor(Cursor.getPredefinedCursor(model.isMissing() ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
        }

        private Rectangle closeBounds() {
            return new Rectangle(getWidth() - CLOSE_SIZE - 8, 8, CLOSE_SIZE, CLOSE_SIZE);
        }

        @Override
        void onMouseMoved(Point p) {
            boolean over = p != null && closeBounds().contains(p);
            if (over != hoverClose) {
                hoverClose = over;
                setToolTipText(over ? getLocaleString("startpage_remove") : shortenPath(model.getPath()));
                repaint();
            }
        }

        @Override
        void onClick(Point p) {
            if (closeBounds().contains(p)) {
                RecentFilesMenu.removeFromRecentFiles(model.getPath());
            } else if (!model.isMissing()) {
                RecentFilesMenu.openRecentConfig(model.getPath(), model.getConfigType());
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = prepare(g);
            Shape shape = cardShape();
            boolean live = !model.isMissing();

            g2.setColor(cardBackground());
            g2.fill(shape);

            // thumbnail, clipped to the card's rounded top
            Shape oldClip = g2.getClip();
            g2.clip(shape);
            g2.clipRect(0, 0, getWidth(), THUMB_HEIGHT);
            BufferedImage img = thumbnail;
            if (img != null) {
                Composite oldComposite = g2.getComposite();
                if (!live) g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
                // cover-crop the square map image into the thumb area
                int w = getWidth();
                int sh = img.getWidth() * THUMB_HEIGHT / w;
                int sy = (img.getHeight() - sh) / 2;
                g2.drawImage(img, 0, 0, w, THUMB_HEIGHT, 0, sy, img.getWidth(), sy + sh, null);
                g2.setComposite(oldComposite);
            } else {
                paintPlaceholder(g2, getWidth(), THUMB_HEIGHT, live);
            }
            g2.setClip(oldClip);
            g2.setColor(borderColour(false));
            g2.drawLine(1, THUMB_HEIGHT, getWidth() - 2, THUMB_HEIGHT);

            // text
            int x = 14;
            int y = THUMB_HEIGHT + 24;
            Font base = getFont() != null ? getFont() : UIManager.getFont("Label.font");
            Font nameFont = base.deriveFont(Font.BOLD, base.getSize2D() + 2f);
            Font smallFont = base.deriveFont(base.getSize2D() - 0.5f);
            int textWidth = getWidth() - 2 * x;

            g2.setFont(nameFont);
            g2.setColor(live ? colour("Label.foreground", Color.DARK_GRAY) : secondaryText());
            g2.drawString(ellipsize(g2, model.getDisplayName(), textWidth), x, y);

            y += 20;
            g2.setFont(smallFont);
            String kind = model.getConfigType() == CONFIG_ROUTEMANAGER ? getLocaleString("startpage_routes") + "  \u00B7  " : "";
            g2.setColor(live ? colour("Label.foreground", Color.DARK_GRAY) : secondaryText());
            g2.drawString(ellipsize(g2, kind + model.getSavegameName(), textWidth), x, y);

            y += 18;
            if (live) {
                g2.setColor(secondaryText());
                g2.drawString(ellipsize(g2, dateLine(model), textWidth), x, y);
            } else {
                g2.setColor(colour("Actions.Red", new Color(0xDB5860)));
                g2.drawString(getLocaleString("startpage_not_found"), x, y);
            }

            // border, highlighted on hover for cards that open
            g2.setColor(borderColour(hover && live));
            g2.setStroke(new BasicStroke(hover && live ? 2f : 1f));
            g2.draw(hover && live ? new RoundRectangle2D.Float(1f, 1f, getWidth() - 2f, getHeight() - 2f, ARC, ARC) : shape);

            if (hover) paintCloseButton(g2);
            g2.dispose();
        }

        private void paintCloseButton(Graphics2D g2) {
            Rectangle r = closeBounds();
            g2.setColor(new Color(0, 0, 0, hoverClose ? 170 : 110));
            g2.fill(new Ellipse2D.Float(r.x, r.y, r.width, r.height));
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int c = 6;
            g2.drawLine(r.x + c, r.y + c, r.x + r.width - c, r.y + r.height - c);
            g2.drawLine(r.x + r.width - c, r.y + c, r.x + c, r.y + r.height - c);
        }
    }

    private class OpenCard extends BaseCard {
        OpenCard() {
            setToolTipText(getLocaleString("startpage_open_hint"));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        void onClick(Point p) {
            OpenConfigMenu.chooseAndOpenConfig();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = prepare(g);
            Color accent = colour("Component.focusColor", new Color(0x2675BF));
            if (hover) {
                g2.setColor(cardBackground());
                g2.fill(cardShape());
            }
            g2.setColor(hover ? accent : borderColour(false));
            g2.setStroke(new BasicStroke(hover ? 2f : 1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{6f, 5f}, 0f));
            g2.draw(new RoundRectangle2D.Float(1f, 1f, getWidth() - 2f, getHeight() - 2f, ARC, ARC));

            // plus sign in a circle
            int d = 52;
            int cx = getWidth() / 2;
            int cy = THUMB_HEIGHT / 2 + 14;
            g2.setColor(hover ? accent : secondaryText());
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new Ellipse2D.Float(cx - d / 2f, cy - d / 2f, d, d));
            g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(cx - 11, cy, cx + 11, cy);
            g2.drawLine(cx, cy - 11, cx, cy + 11);

            Font base = getFont() != null ? getFont() : UIManager.getFont("Label.font");
            g2.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 2f));
            g2.setColor(hover ? accent : colour("Label.foreground", Color.DARK_GRAY));
            drawCentred(g2, getLocaleString("startpage_open"), THUMB_HEIGHT + 34);
            g2.setFont(base.deriveFont(base.getSize2D() - 0.5f));
            g2.setColor(secondaryText());
            drawCentred(g2, ellipsize(g2, getLocaleString("startpage_open_hint"), getWidth() - 24), THUMB_HEIGHT + 56);
            g2.dispose();
        }

        private void drawCentred(Graphics2D g2, String text, int y) {
            g2.drawString(text, (getWidth() - g2.getFontMetrics().stringWidth(text)) / 2, y);
        }
    }

    //
    // Helpers
    //

    private static void paintPlaceholder(Graphics2D g2, int w, int h, boolean live) {
        Color top = colour("Panel.background", new Color(0xF2F2F2));
        Color bottom = new Color(top.getRed() * 9 / 10, top.getGreen() * 9 / 10, top.getBlue() * 9 / 10);
        g2.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
        g2.fillRect(0, 0, w, h);
        // a faint map grid, so the placeholder reads as "map" without an image
        g2.setColor(new Color(0, 0, 0, live ? 22 : 12));
        for (int x = 0; x < w; x += 22) g2.drawLine(x, 0, x, h);
        for (int y = 0; y < h; y += 22) g2.drawLine(0, y, w, y);
        String text = getLocaleString("startpage_no_image");
        g2.setColor(secondaryText());
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, (w - fm.stringWidth(text)) / 2, h / 2 + fm.getAscent() / 2);
    }

    private static String dateLine(RecentConfigCard card) {
        if (card.getLastOpened() > 0) {
            return getLocaleString("startpage_opened").replace("{date}", formatDate(card.getLastOpened()));
        }
        // entries saved before the date was stored: show when the file last changed
        long modified = new File(card.getPath()).lastModified();
        return modified > 0 ? getLocaleString("startpage_modified").replace("{date}", formatDate(modified)) : "";
    }

    private static String formatDate(long millis) {
        return DATE_FORMAT.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()));
    }

    static String shortenPath(String path) {
        String home = System.getProperty("user.home");
        if (home != null && !home.isEmpty() && path.startsWith(home)) return "~" + path.substring(home.length());
        return path;
    }

    private static String ellipsize(Graphics2D g2, String text, int maxWidth) {
        FontMetrics fm = g2.getFontMetrics();
        if (fm.stringWidth(text) <= maxWidth) return text;
        String dots = "\u2026";
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end) + dots) > maxWidth) end--;
        return text.substring(0, end) + dots;
    }

    private static Color colour(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c != null ? c : fallback;
    }

    private static Color cardBackground() { return colour("TextField.background", Color.WHITE); }
    private static Color secondaryText() { return colour("Label.disabledForeground", new Color(0x8C8C8C)); }
    private static Color borderColour(boolean highlighted) {
        return highlighted ? colour("Component.focusColor", new Color(0x2675BF)) : colour("Component.borderColor", new Color(0xC2C2C2));
    }
}
