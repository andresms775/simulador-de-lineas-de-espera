package simuladorcolas; 
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class GeneradorReporte {

    public String generarTextoReporte(SimuladorColas sim) {
        StringBuilder sb = new StringBuilder();
        Locale loc = Locale.US;

        sb.append("============================================================\n");
        sb.append("REPORTE DE SIMULACION DE LINEAS DE ESPERA Y TIEMPOS DE ATENCION\n");
        sb.append("============================================================\n");
        sb.append(String.format(loc, "Modelo / Disciplina : %s%n", sim.getModelo().getNombre()));
        sb.append(String.format(loc, "Servidores (c)      : %d%n", sim.getNumServidores()));
        sb.append(String.format(loc, "Tasa llegadas (lam) : %.4f%n", sim.getLambda()));
        sb.append(String.format(loc, "Tasa servicio (mu)  : %.4f%n", sim.getMu()));
        sb.append(String.format(loc, "Utilizacion (rho)   : %.4f (%s)%n",
                sim.getRho(), sim.esEstable() ? "Estable < 1" : "Inestable >= 1"));
        sb.append(String.format(loc, "Tiempo simulado (t) : %.4f%n%n", sim.getReloj()));

        sb.append("--- INDICADORES DE NACIMIENTO Y MUERTE ---\n");
        sb.append(String.format(loc, "Estado actual N(t)  : %d (En cola: %d)%n",
                sim.getEstadoActualN(), sim.getCola().tamanio()));
        sb.append(String.format(loc, "Total nacimientos   : %d%n", sim.getTotalNacimientos()));
        sb.append(String.format(loc, "Total muertes       : %d%n", sim.getTotalMuertes()));
        sb.append(String.format(loc, "Tasa nac. efectiva  : %.4f%n", sim.getTasaNacimientoEfectiva()));
        sb.append(String.format(loc, "Tasa mue. efectiva  : %.4f%n", sim.getTasaMuerteEfectiva()));
        sb.append(String.format(loc, "Prob. vacio (P0)    : %.4f%n%n", sim.getP0()));

        sb.append("--- MEDIDAS DE DESEMPENO Y LEY DE LITTLE ---\n");
        sb.append(String.format(loc, "L  (obs / Little)   : %.4f / %.4f%n",
                sim.getLObservada(), sim.getLLittle()));
        sb.append(String.format(loc, "Lq (obs / Little)   : %.4f / %.4f%n",
                sim.getLqObservada(), sim.getLqLittle()));
        sb.append(String.format(loc, "W  promedio sist.   : %.4f%n", sim.getWObservada()));
        sb.append(String.format(loc, "Wq promedio cola    : %.4f%n%n", sim.getWqObservada()));

        sb.append("--- DETALLE DE TIEMPOS POR CLIENTE ---\n");
        sb.append("ID | Prio | Llegada  | Inicio   | Fin      | Espera(Wq) | Servicio | Sistema(W)\n");
        sb.append("--------------------------------------------------------------------------------\n");

        double tRef = sim.getReloj();
        for (Cliente c : sim.getTodosLosClientes()) {
            String inicioStr = c.yaInicioServicio()
                    ? String.format(loc, "%8.3f", c.getTiempoInicioServicio())
                    : "   --   ";
            String finStr = c.yaFinalizoServicio()
                    ? String.format(loc, "%8.3f", c.getTiempoFinServicio())
                    : "   --   ";

            sb.append(String.format(loc, "%2d |  P%d  | %8.3f | %s | %s | %10.3f | %8.3f | %10.3f%n",
                    c.getId(),
                    c.getPrioridad(),
                    c.getTiempoLlegada(),
                    inicioStr,
                    finStr,
                    c.getTiempoEsperaCola(tRef),
                    c.getTiempoServicio(),
                    c.getTiempoEnSistema(tRef)));
        }

        return sb.toString();
    }

    public String generarCsv(SimuladorColas sim) {
        StringBuilder sb = new StringBuilder();
        Locale loc = Locale.US;
        sb.append("id,prioridad,llegada,inicio_servicio,fin_servicio,espera_cola_wq,servicio,sistema_w\n");

        double tRef = sim.getReloj();
        for (Cliente c : sim.getTodosLosClientes()) {
            sb.append(String.format(loc, "%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f%n",
                    c.getId(),
                    c.getPrioridad(),
                    c.getTiempoLlegada(),
                    c.yaInicioServicio() ? c.getTiempoInicioServicio() : -1.0,
                    c.yaFinalizoServicio() ? c.getTiempoFinServicio() : -1.0,
                    c.getTiempoEsperaCola(tRef),
                    c.getTiempoServicio(),
                    c.getTiempoEnSistema(tRef)));
        }
        return sb.toString();
    }

    public File guardarReporteEnArchivo(SimuladorColas sim, File archivoDestino) throws IOException {
        boolean esCsv = archivoDestino.getName().toLowerCase(Locale.ROOT).endsWith(".csv");
        String contenido = esCsv ? generarCsv(sim) : generarTextoReporte(sim);

        try (BufferedWriter bw = new BufferedWriter(
                new FileWriter(archivoDestino, StandardCharsets.UTF_8))) {
            bw.write(contenido);
        }
        return archivoDestino;
    }
}