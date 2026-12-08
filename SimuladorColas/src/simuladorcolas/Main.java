package simuladorcolas;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            VentanaSimulacion ventana = new VentanaSimulacion();
            ventana.setVisible(true);
        });
    }
}