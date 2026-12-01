package AutoDriveEditor.Managers;

import org.junit.Test;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.Assert.*;

/**
 * Selection rule 3: undo selects the nodes of the step it undid, as each change reports them. Every
 * undo step of the editor must therefore report its nodes; one that keeps the interface's empty
 * default would undo without showing what came back.
 */
public class ChangeablesReportNodesTest {

    private static List<Class<?>> changeables() throws IOException, URISyntaxException, ClassNotFoundException {
        Path classes = Paths.get(ChangeManager.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<Class<?>> found = new ArrayList<>();
        ClassLoader loader = ChangeManager.class.getClassLoader();
        try (Stream<Path> files = Files.walk(classes)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".class"))::iterator) {
                String name = classes.relativize(file).toString().replace('\\', '/');
                name = name.substring(0, name.length() - ".class".length()).replace('/', '.');
                Class<?> c = Class.forName(name, false, loader);
                if (!c.isInterface() && ChangeManager.Changeable.class.isAssignableFrom(c)) found.add(c);
            }
        }
        return found;
    }

    @Test
    public void everyUndoStepReportsTheNodesItChanged() throws Exception {
        List<Class<?>> all = changeables();
        // the scan itself works: the editor has more than twenty kinds of undo step
        assertTrue("found only " + all, all.size() >= 20);
        List<String> silent = new ArrayList<>();
        for (Class<?> c : all) {
            if (c.getMethod("getChangedNodes").getDeclaringClass() == ChangeManager.Changeable.class) silent.add(c.getName());
        }
        assertEquals("these undo steps do not report their nodes", new ArrayList<String>(), silent);
    }
}
