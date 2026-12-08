package simuladorcolas;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class VentanaSimulacion extends JFrame {

    private final SimuladorColas simulador;
    private final GeneradorReporte generadorReporte = new GeneradorReporte();

    private final JComboBox<SimuladorColas.TipoModelo> comboModelo =
            new JComboBox<>(SimuladorColas.TipoModelo.values());
    private final JSpinner spinnerLambda =
            new JSpinner(new SpinnerNumberModel(4.0, 0.2, 50.0, 0.5));
    private final JSpinner spinnerMu =
            new JSpinner(new SpinnerNumberModel(6.0, 0.2, 50.0, 0.5));
    private final JSpinner spinnerServidores =
            new JSpinner(new SpinnerNumberModel(2, 1, 8, 1));
    // Velocidad mas lenta por defecto para apreciar mejor cada modelo
    private final JSpinner spinnerVelocidad =
            new JSpinner(new SpinnerNumberModel(0.35, 0.05, 5.0, 0.05));

    private final JButton btnIniciarPausar = new JButton("Iniciar");
    private final JButton btnReiniciar = new JButton("Reiniciar");
    private final JButton btnVerReporte = new JButton("Ver / Guardar Reporte");

    private final JTextArea areaMetricas = new JTextArea(22, 30);
    private final PanelAnimacion panelAnimacion = new PanelAnimacion();
    private final Timer timerAnimacion;

    private boolean enEjecucion = false;

    // Registro para detectar cuando un cliente pasa de cola a servidor y animar su salida
    private final Map<Integer, Integer> clienteAServidorAnterior = new HashMap<>();
    private final List<ClienteEnTransito> clientesEnTransito = new ArrayList<>();

    private static class ClienteEnTransito {
        final Cliente cliente;
        final int servidorId;
        double xActual;
        double yActual;
        final double xDestino;
        final double yDestino;
        double progreso = 0.0; // 0.0 -> 1.0

        ClienteEnTransito(Cliente cliente, int servidorId, double xInicio, double yInicio, double xDestino, double yDestino) {
            this.cliente = cliente;
            this.servidorId = servidorId;
            this.xActual = xInicio;
            this.yActual = yInicio;
            this.xDestino = xDestino;
            this.yDestino = yDestino;
        }

        boolean avanzar(double deltaProgreso) {
            progreso = Math.min(1.0, progreso + deltaProgreso);
            double t = 1.0 - Math.pow(1.0 - progreso, 2.0); // ease-out suave
            xActual = xActual + (xDestino - xActual) * Math.min(1.0, t * 0.35 + deltaProgreso);
            yActual = yActual + (yDestino - yActual) * Math.min(1.0, t * 0.35 + deltaProgreso);
            if (progreso >= 1.0) {
                xActual = xDestino;
                yActual = yDestino;
                return true;
            }
            return false;
        }
    }

    public VentanaSimulacion() {
        super("Simulador Grafico de Lineas de Espera (Nacimiento y Muerte)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        SimuladorColas.TipoModelo modeloInicial = (SimuladorColas.TipoModelo) comboModelo.getSelectedItem();
        double lamInicial = (Double) spinnerLambda.getValue();
        double muInicial = (Double) spinnerMu.getValue();
        int cInicial = calcularServidoresParaModelo(modeloInicial);
        spinnerServidores.setValue(cInicial);

        this.simulador = new SimuladorColas(modeloInicial, lamInicial, muInicial, cInicial);

        add(construirPanelControles(), BorderLayout.NORTH);
        add(panelAnimacion, BorderLayout.CENTER);
        add(construirPanelMetricas(), BorderLayout.EAST);

        configurarEventos();

        // Refresca cada 45 ms con avance lento y fluido
        timerAnimacion = new Timer(45, e -> {
            double dtBase = 0.025;
            double vel = (Double) spinnerVelocidad.getValue();
            simulador.avanzarPaso(dtBase * vel);
            panelAnimacion.detectarNuevasAsignaciones();
            panelAnimacion.avanzarTransitos(0.045 * Math.max(0.4, vel * 2.2));
            actualizarMetricas();
            panelAnimacion.repaint();
        });

        actualizarMetricas();
        pack();
        setMinimumSize(new Dimension(1150, 700));
        setLocationRelativeTo(null);
    }

    private JPanel construirPanelControles() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        panel.setBorder(BorderFactory.createTitledBorder("Configuracion del Modelo y Parametros"));

        panel.add(new JLabel("Modelo:"));
        panel.add(comboModelo);

        panel.add(new JLabel("Llegadas (λ):"));
        panel.add(spinnerLambda);

        panel.add(new JLabel("Servicio (μ):"));
        panel.add(spinnerMu);

        panel.add(new JLabel("Servidores (c):"));
        panel.add(spinnerServidores);

        panel.add(new JLabel("Velocidad:"));
        panel.add(spinnerVelocidad);

        panel.add(btnIniciarPausar);
        panel.add(btnReiniciar);
        panel.add(btnVerReporte);

        return panel;
    }

    private JPanel construirPanelMetricas() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(BorderFactory.createTitledBorder("Estadisticas en Tiempo Real y Nacimiento/Muerte"));

        areaMetricas.setEditable(false);
        areaMetricas.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        panel.add(new JScrollPane(areaMetricas), BorderLayout.CENTER);

        return panel;
    }

    private void configurarEventos() {
        comboModelo.addActionListener(e -> {
            SimuladorColas.TipoModelo seleccionado = (SimuladorColas.TipoModelo) comboModelo.getSelectedItem();
            if (seleccionado != null) {
                if (seleccionado == SimuladorColas.TipoModelo.MMC_FIFO) {
                    spinnerServidores.setEnabled(true);
                    if ((Integer) spinnerServidores.getValue() < 2) {
                        spinnerServidores.setValue(2);
                    }
                } else {
                    spinnerServidores.setValue(1);
                    spinnerServidores.setEnabled(false);
                }
                reiniciarSimulacion();
            }
        });

        spinnerLambda.addChangeListener(e -> reiniciarSimulacion());
        spinnerMu.addChangeListener(e -> reiniciarSimulacion());
        spinnerServidores.addChangeListener(e -> reiniciarSimulacion());

        btnIniciarPausar.addActionListener(e -> {
            if (enEjecucion) {
                timerAnimacion.stop();
                enEjecucion = false;
                btnIniciarPausar.setText("Iniciar");
            } else {
                timerAnimacion.start();
                enEjecucion = true;
                btnIniciarPausar.setText("Pausar");
            }
        });

        btnReiniciar.addActionListener(e -> reiniciarSimulacion());

        btnVerReporte.addActionListener(e -> mostrarDialogoReporte());
    }

    private int calcularServidoresParaModelo(SimuladorColas.TipoModelo modelo) {
        if (modelo == SimuladorColas.TipoModelo.MMC_FIFO) {
            return Math.max(2, (Integer) spinnerServidores.getValue());
        }
        spinnerServidores.setEnabled(false);
        return 1;
    }

    private void reiniciarSimulacion() {
        SimuladorColas.TipoModelo modelo = (SimuladorColas.TipoModelo) comboModelo.getSelectedItem();
        if (modelo == null) return;
        double lam = (Double) spinnerLambda.getValue();
        double mu = (Double) spinnerMu.getValue();
        int c = (modelo == SimuladorColas.TipoModelo.MMC_FIFO) ? (Integer) spinnerServidores.getValue() : 1;

        clienteAServidorAnterior.clear();
        clientesEnTransito.clear();
        simulador.configurarYReiniciar(modelo, lam, mu, c);
        actualizarMetricas();
        panelAnimacion.repaint();
    }

    private void actualizarMetricas() {
        Locale loc = Locale.US;
        String estabilidad = simulador.esEstable() ? "ESTABLE (rho < 1)" : "INESTABLE (rho >= 1)";
        StringBuilder sb = new StringBuilder();

        sb.append(String.format(loc, "Reloj (t)       : %.2f%n", simulador.getReloj()));
        sb.append(String.format(loc, "Estado N(t)     : %d clientes%n", simulador.getEstadoActualN()));
        sb.append(String.format(loc, "En cola / Serv. : %d / %d%n",
                simulador.getCola().tamanio(),
                simulador.getEstadoActualN() - simulador.getCola().tamanio()));
        sb.append(String.format(loc, "Utilizacion (ρ) : %.4f%n", simulador.getRho()));
        sb.append("Condicion       : ").append(estabilidad).append("\n\n");

        sb.append("--- NACIMIENTO Y MUERTE ---\n");
        sb.append(String.format(loc, "Nacimientos     : %d%n", simulador.getTotalNacimientos()));
        sb.append(String.format(loc, "Muertes (salid) : %d%n", simulador.getTotalMuertes()));
        sb.append(String.format(loc, "Tasa nac. ef.   : %.4f%n", simulador.getTasaNacimientoEfectiva()));
        sb.append(String.format(loc, "Tasa mue. ef.   : %.4f%n", simulador.getTasaMuerteEfectiva()));
        sb.append(String.format(loc, "Prob. vacio P0  : %.4f%n\n", simulador.getP0()));

        sb.append("--- TIEMPOS Y PROMEDIOS ---\n");
        sb.append(String.format(loc, "L  (en sistema) : %.4f%n", simulador.getLObservada()));
        sb.append(String.format(loc, "Lq (en cola)    : %.4f%n", simulador.getLqObservada()));
        sb.append(String.format(loc, "W  (t. sistema) : %.4f%n", simulador.getWObservada()));
        sb.append(String.format(loc, "Wq (t. cola)    : %.4f%n\n", simulador.getWqObservada()));

        sb.append("--- LEY DE LITTLE ---\n");
        sb.append(String.format(loc, "L vs lam*W      : %.3f vs %.3f%n",
                simulador.getLObservada(), simulador.getLLittle()));
        sb.append(String.format(loc, "Lq vs lam*Wq    : %.3f vs %.3f%n",
                simulador.getLqObservada(), simulador.getLqLittle()));

        areaMetricas.setText(sb.toString());
    }

    private void mostrarDialogoReporte() {
        boolean estabaCorriendo = enEjecucion;
        if (estabaCorriendo) {
            timerAnimacion.stop();
            enEjecucion = false;
            btnIniciarPausar.setText("Iniciar");
        }

        String textoReporte = generadorReporte.generarTextoReporte(simulador);
        JTextArea visor = new JTextArea(textoReporte, 28, 82);
        visor.setEditable(false);
        visor.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        JPanel panelDialogo = new JPanel(new BorderLayout(8, 8));
        panelDialogo.add(new JScrollPane(visor), BorderLayout.CENTER);

        JButton btnGuardar = new JButton("Guardar como .TXT o .CSV");
        btnGuardar.addActionListener(ev -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File("reporte_linea_espera.txt"));
            int opcion = chooser.showSaveDialog(this);
            if (opcion == JFileChooser.APPROVE_OPTION) {
                try {
                    File guardado = generadorReporte.guardarReporteEnArchivo(simulador, chooser.getSelectedFile());
                    JOptionPane.showMessageDialog(this, "Reporte guardado en:\n" + guardado.getAbsolutePath());
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(this, "Error al guardar: " + ex.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        JPanel sur = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        sur.add(btnGuardar);
        panelDialogo.add(sur, BorderLayout.SOUTH);

        JOptionPane.showMessageDialog(this, panelDialogo, "Reporte de Tiempos de Atencion", JOptionPane.PLAIN_MESSAGE);
    }

    private class PanelAnimacion extends JPanel {

        private final Map<Integer, Point> posicionesCola = new HashMap<>();
        private final Map<Integer, Point> posicionesServidores = new HashMap<>();

        public PanelAnimacion() {
            setBackground(new Color(248, 250, 252));
            setBorder(BorderFactory.createTitledBorder("Orden de Atencion (Salida de Cola -> Servidor)"));
        }

        public void detectarNuevasAsignaciones() {
            for (Servidor s : simulador.getServidores()) {
                if (!s.estaLibre()) {
                    Cliente c = s.getClienteActual();
                    Integer srvPrevio = clienteAServidorAnterior.get(c.getId());
                    if (srvPrevio == null) {
                        Point origen = posicionesCola.getOrDefault(c.getId(), new Point(40, 100));
                        Point destino = posicionesServidores.getOrDefault(s.getId(), new Point(120, 270));
                        clientesEnTransito.add(new ClienteEnTransito(
                                c, s.getId(), origen.x, origen.y, destino.x, destino.y));
                        clienteAServidorAnterior.put(c.getId(), s.getId());
                    }
                }
            }
        }

        public void avanzarTransitos(double paso) {
            Iterator<ClienteEnTransito> it = clientesEnTransito.iterator();
            while (it.hasNext()) {
                ClienteEnTransito tr = it.next();
                Point destActual = posicionesServidores.get(tr.servidorId);
                if (destActual != null) {
                    tr.xActual += (destActual.x - tr.xActual) * 0.08;
                    tr.yActual += (destActual.y - tr.yActual) * 0.08;
                }
                if (tr.avanzar(paso)) {
                    it.remove();
                }
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int ancho = getWidth();
            int alto = getHeight();

            g2.setColor(new Color(30, 41, 59));
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            g2.drawString("Modelo: " + simulador.getModelo().getNombre()
                    + "   |   Disciplina: " + simulador.getCola().getDisciplina(), 20, 28);

            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            g2.drawString("Siguiente en salir de la cola -> izquierda | Animacion muestra el movimiento hacia el servidor", 20, 48);

            // Zona de cola
            int colaX = 20;
            int colaY = 64;
            int colaW = ancho - 40;
            int colaH = 128;

            g2.setColor(new Color(226, 232, 240));
            g2.fillRoundRect(colaX, colaY, colaW, colaH, 14, 14);
            g2.setColor(new Color(100, 116, 139));
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(colaX, colaY, colaW, colaH, 14, 14);

            posicionesCola.clear();
            List<Cliente> ordenCola = simulador.getCola().obtenerOrdenAtencion();
            int pasoX = 84;
            int maxVisibles = Math.max(1, (colaW - 30) / pasoX);
            int limite = Math.min(ordenCola.size(), maxVisibles);

            for (int i = 0; i < limite; i++) {
                Cliente c = ordenCola.get(i);
                int bx = colaX + 16 + i * pasoX;
                int by = colaY + 24;
                posicionesCola.put(c.getId(), new Point(bx, by));
                dibujarCuadroCliente(g2, c, bx, by, "#" + (i + 1));
            }

            for (int i = limite; i < ordenCola.size(); i++) {
                Cliente c = ordenCola.get(i);
                int bx = colaX + 16 + (limite - 1) * pasoX;
                int by = colaY + 24;
                posicionesCola.put(c.getId(), new Point(bx, by));
            }

            if (ordenCola.size() > limite) {
                g2.setColor(new Color(15, 23, 42));
                g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                g2.drawString("+" + (ordenCola.size() - limite) + " mas en cola", colaX + 16, colaY + colaH - 10);
            } else if (ordenCola.isEmpty()) {
                g2.setColor(new Color(100, 116, 139));
                g2.drawString("Cola vacia", colaX + 20, colaY + 62);
            }

            // Zona de servidores
            List<Servidor> servidores = simulador.getServidores();
            int srvY = 224;
            int srvH = Math.max(145, alto - srvY - 26);
            int cols = Math.min(servidores.size(), 4);
            int gap = 16;
            int srvW = Math.max(165, (ancho - 40 - gap * (cols - 1)) / Math.max(1, cols));

            posicionesServidores.clear();
            for (int i = 0; i < servidores.size(); i++) {
                Servidor s = servidores.get(i);
                int colIdx = i % cols;
                int rowIdx = i / cols;
                int sx = 20 + colIdx * (srvW + gap);
                int sy = srvY + rowIdx * (srvH + gap);
                posicionesServidores.put(s.getId(), new Point(sx + 18, sy + 56));

                boolean ocupado = !s.estaLibre();
                g2.setColor(ocupado ? new Color(254, 243, 199) : new Color(220, 252, 231));
                g2.fillRoundRect(sx, sy, srvW, srvH, 14, 14);

                g2.setColor(ocupado ? new Color(217, 119, 6) : new Color(22, 163, 74));
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(sx, sy, srvW, srvH, 14, 14);

                g2.setColor(new Color(15, 23, 42));
                g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
                g2.drawString("Servidor #" + s.getId(), sx + 14, sy + 24);

                g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
                if (ocupado) {
                    Cliente actual = s.getClienteActual();
                    g2.drawString("Estado: Ocupado", sx + 14, sy + 44);
                    g2.drawString("Atendiendo: C" + actual.getId() + " (P" + actual.getPrioridad() + ")", sx + 14, sy + 114);
                    g2.drawString(String.format(Locale.US, "Fin est.: %.2f", s.getTiempoFinActual()), sx + 14, sy + 132);
                } else {
                    g2.drawString("Estado: Libre", sx + 14, sy + 44);
                }
            }

            // Dibujar cuadritos que van saliendo de la cola hacia el servidor
            for (ClienteEnTransito tr : clientesEnTransito) {
                dibujarCuadroCliente(g2, tr.cliente, (int) Math.round(tr.xActual), (int) Math.round(tr.yActual), "SALIENDO");
            }
        }

        private void dibujarCuadroCliente(Graphics2D g2, Cliente c, int bx, int by, String etiquetaExtra) {
            Color colorCliente = switch (c.getPrioridad()) {
                case 1 -> new Color(220, 38, 38);   // Alta prioridad: rojo
                case 2 -> new Color(37, 99, 235);   // Media / estandar: azul
                default -> new Color(107, 114, 128); // Baja prioridad: gris
            };

            g2.setColor(colorCliente);
            g2.fillRoundRect(bx, by, 72, 72, 12, 12);

            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(bx, by, 72, 72, 12, 12);

            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            g2.drawString("C" + c.getId() + " (P" + c.getPrioridad() + ")", bx + 8, by + 20);

            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
            g2.drawString(String.format(Locale.US, "Ll: %.1f", c.getTiempoLlegada()), bx + 8, by + 37);

            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
            g2.drawString(etiquetaExtra, bx + 8, by + 56);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new VentanaSimulacion().setVisible(true));
    }
}