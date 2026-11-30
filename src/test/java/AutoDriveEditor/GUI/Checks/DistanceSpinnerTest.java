package AutoDriveEditor.GUI.Checks;

import org.junit.Test;

import javax.swing.*;
import java.util.Locale;

import static org.junit.Assert.assertEquals;

public class DistanceSpinnerTest {

    @Test
    public void theDistanceUsesADecimalPointWhateverTheLocale() throws Exception {
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(Locale.FRANCE);
            JSpinner spinner = ChecksPanel.distanceSpinner(0.1);
            JFormattedTextField field = ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
            assertEquals("0.10", field.getText());
            field.setText("0.25");
            field.commitEdit();
            assertEquals(0.25, ((Number) spinner.getValue()).doubleValue(), 1e-9);
        } finally {
            Locale.setDefault(saved);
        }
    }
}
