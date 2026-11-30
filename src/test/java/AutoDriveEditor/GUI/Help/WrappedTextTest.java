package AutoDriveEditor.GUI.Help;

import org.junit.Test;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.Assert.*;

public class WrappedTextTest {

    private static final String TEXT = "Rectangular selection. Right click this button to swap between rectangle and freeform selection.";

    private static FontMetrics metrics() {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        return g.getFontMetrics(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
    }

    @Test
    public void everyLineFitsTheWidth() {
        FontMetrics fm = metrics();
        for (int width : new int[]{120, 300, 420}) {
            for (String line : WrappedText.wrapLines(TEXT, fm, width)) {
                assertTrue(width + ": " + line, fm.stringWidth(line) <= width);
            }
        }
    }

    @Test
    public void wrappingKeepsEveryWordInOrder() {
        List<String> lines = WrappedText.wrapLines(TEXT, metrics(), 150);
        assertTrue(lines.size() > 1);
        assertEquals(TEXT, String.join(" ", lines));
    }

    @Test
    public void aWiderPanelNeedsFewerLines() {
        FontMetrics fm = metrics();
        assertTrue(WrappedText.wrapLines(TEXT, fm, 420).size() < WrappedText.wrapLines(TEXT, fm, 200).size());
    }

    @Test
    public void aWordLongerThanTheWidthIsCut() {
        FontMetrics fm = metrics();
        List<String> lines = WrappedText.wrapLines("Supercalifragilisticexpialidocious", fm, 60);
        assertTrue(lines.size() > 1);
        for (String line : lines) assertTrue(fm.stringWidth(line) <= 60);
        assertEquals("Supercalifragilisticexpialidocious", String.join("", lines));
    }

    @Test
    public void heightFollowsTheWidth() {
        WrappedText text = new WrappedText(TEXT);
        text.setSize(420, 10);
        int wide = text.getPreferredSize().height;
        text.setSize(200, 10);
        int narrow = text.getPreferredSize().height;
        assertTrue(narrow > wide);
    }

    @Test
    public void explicitLineBreaksAreKept() {
        assertEquals(2, WrappedText.wrapLines("one\ntwo", metrics(), 400).size());
    }

    @Test
    public void theTextCanChangeAndTheHeightFollows() {
        WrappedText t = new WrappedText("one");
        t.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        int oneLine = t.getPreferredSize().height;
        t.setText("one\ntwo\nthree");
        assertEquals("one\ntwo\nthree", t.getText());
        assertTrue(t.getPreferredSize().height > oneLine);
        t.setText(null);
        assertEquals("", t.getText());
    }

    /** Records the relayouts it asks for instead of posting them to the EDT. */
    private static final class Probe extends WrappedText {
        int relayouts;
        Probe(String text) {
            super(text);
            setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        }
        @Override void requestRelayout() { relayouts++; }
    }

    @Test
    public void aWidthThatChangesTheLineCountAsksForARelayoutOnce() {
        Probe t = new Probe(TEXT + " " + TEXT);
        // measured before the first layout, at the fallback width
        int early = t.getPreferredSize().height;
        t.setBounds(0, 0, 1200, early);
        assertEquals(1, t.relayouts);
        // the relayout measures at the real width; the same bounds then ask for nothing more
        int real = t.getPreferredSize().height;
        assertTrue(real < early);
        t.setBounds(0, 0, 1200, real);
        assertEquals(1, t.relayouts);
    }

    @Test
    public void newTextMeasuredAtTheOldWidthIsRelaidWhenItsWidthArrives() {
        Probe t = new Probe("short");
        t.setBounds(0, 0, 1200, t.getPreferredSize().height);
        t.setText(TEXT + " " + TEXT + " " + TEXT);
        t.setSize(0, 0);
        int early = t.getPreferredSize().height;
        t.setBounds(0, 0, 1200, early);
        assertTrue(t.relayouts >= 1);
    }

    @Test
    public void thePreferredHeightMatchesTheWrappedLinesAtTheGivenWidth() {
        // plain words only: key and mouse words are drawn wider than wrapLines() measures them
        Probe t = new Probe("The editor reads the ground height from the heightmap, divided by its scale, for every new node it adds.");
        t.setBounds(0, 0, 160, 10);
        int lines = WrappedText.wrapLines(t.getText(), t.getFontMetrics(t.getFont()), 160).size();
        int lineHeight = t.getFontMetrics(t.getFont()).getHeight() + 3;
        assertEquals(lines * lineHeight, t.getPreferredSize().height);
    }
}
