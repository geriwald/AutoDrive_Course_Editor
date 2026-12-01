package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.GUI.View.DockablePanel;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/** Paints a Tool panel off screen, to compare it before and after a gesture. */
final class ToolPanelRender {

    private ToolPanelRender() { }

    /** A Tool panel for the current tool, at the dock width. */
    static ToolPanel panel() {
        ToolPanel p = new ToolPanel();
        p.refresh(true);
        p.setSize(DockablePanel.DOCK_WIDTH, 700);
        return p;
    }

    static BufferedImage render(JComponent c) throws Exception {
        BufferedImage[] img = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            layoutTree(c);
            img[0] = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img[0].createGraphics();
            c.paint(g);
            g.dispose();
        });
        return img[0];
    }

    /** Writes the image when -D{property}=path is given (headless review renders). */
    static void saveIfAsked(String property, BufferedImage img) throws Exception {
        String path = System.getProperty(property);
        if (path != null) ImageIO.write(img, "png", new File(path));
    }

    static int differingPixels(BufferedImage x, BufferedImage y) {
        int n = 0;
        for (int i = 0; i < x.getWidth(); i++)
            for (int j = 0; j < x.getHeight(); j++) if (x.getRGB(i, j) != y.getRGB(i, j)) n++;
        return n;
    }

    private static void layoutTree(Container c) {
        c.doLayout();
        for (Component ch : c.getComponents()) if (ch instanceof Container) layoutTree((Container) ch);
    }
}
