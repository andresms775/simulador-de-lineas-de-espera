package simuladorcolas;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class SimuladorColas {

    public enum TipoModelo {
        MM1_FIFO("1. M/M/1 - FIFO", ColaSimulada.Disciplina.FIFO, 1),
        MM1_LIFO("2. M/M/1 - LIFO", ColaSimulada.Disciplina.LIFO, 1),
        MM1_PRIORIDAD("3. M/M/1 - Prioridad", ColaSimulada.Disciplina.PRIORIDAD, 1),
        MMC_FIFO("4. M/M/c - Multicanal (FIFO)", ColaSimulada.Disciplina.FIFO, 2);

        private final String nombre;
        private final ColaSimulada.Disciplina disciplina;
        private final int servidoresPorDefecto;

        TipoModelo(String nombre, ColaSimulada.Disciplina disciplina, int servidoresPorDefecto) {
            this.nombre = nombre;
            this.disciplina = disciplina;
            this.servidoresPorDefecto = servidoresPorDefecto;
        }

        public String getNombre() { return nombre; }
        public ColaSimulada.Disciplina getDisciplina() { return disciplina; }
        public int getServidoresPorDefecto() { return servidoresPorDefecto; }

        @Override
        public String toString() { return nombre; }
    }

    private TipoModelo modelo;
    private double lambda; // Tasa media de llegadas (clientes / unidad de tiempo)
    private double mu;     // Tasa media de servicio por servidor (clientes / unidad de tiempo)
    private int numServidores;

    private final Random random = new Random();
    private ColaSimulada cola;
    private final List<Servidor> servidores = new ArrayList<>();
    private final List<Cliente> clientesAtendidos = new ArrayList<>();
    private final List<Cliente> todosLosClientes = new ArrayList<>();

    // Reloj y próximos eventos
    private double reloj = 0.0;
    private double proximoTiempoLlegada = 0.0;
    private int siguienteIdCliente = 1;

    // Indicadores de nacimiento y muerte y acumulados de tiempo
    private int totalNacimientos = 0;
    private int totalMuertes = 0;
    private double ultimoTiempoAcumulado = 0.0;
    private double areaSistema = 0.0; // Para L(t)
    private double areaCola = 0.0;    // Para Lq(t)
    private final Map<Integer, Double> tiempoPorEstadoN = new HashMap<>(); // Para Pn y P0

    public SimuladorColas(TipoModelo modelo, double lambda, double mu, int numServidores) {
        configurarYReiniciar(modelo, lambda, mu, numServidores);
    }

    public final void configurarYReiniciar(TipoModelo modelo, double lambda, double mu, int numServidores) {
        this.modelo = modelo;
        this.lambda = Math.max(0.001, lambda);
        this.mu = Math.max(0.001, mu);
        this.numServidores = Math.max(1, numServidores);

        this.cola = new ColaSimulada(modelo.getDisciplina());
        this.servidores.clear();
        for (int i = 1; i <= this.numServidores; i++) {
            servidores.add(new Servidor(i));
        }

        this.clientesAtendidos.clear();
        this.todosLosClientes.clear();
        this.tiempoPorEstadoN.clear();

        this.reloj = 0.0;
        this.ultimoTiempoAcumulado = 0.0;
        this.areaSistema = 0.0;
        this.areaCola = 0.0;
        this.totalNacimientos = 0;
        this.totalMuertes = 0;
        this.siguienteIdCliente = 1;
        this.proximoTiempoLlegada = generarExponencial(this.lambda);
    }

    // Avanza la simulación un paso de tiempo dt (ideal para animación gráfica)
    public void avanzarPaso(double dt) {
        if (dt <= 0) return;
        double tiempoObjetivo = reloj + dt;

        while (true) {
            double siguienteFinServicio = obtenerMenorTiempoFinServicio();
            double proximoEvento = Math.min(proximoTiempoLlegada, siguienteFinServicio);

            if (proximoEvento > tiempoObjetivo) {
                acumularEstadisticasHasta(tiempoObjetivo);
                reloj = tiempoObjetivo;
                break;
            }

            acumularEstadisticasHasta(proximoEvento);
            reloj = proximoEvento;

            if (proximoTiempoLlegada <= siguienteFinServicio) {
                procesarNacimiento();
            } else {
                procesarMuerte();
            }
        }

        despacharColaAServidoresLibres();
    }

    private void procesarNacimiento() {
        totalNacimientos++;
        int prioridad = (modelo == TipoModelo.MM1_PRIORIDAD) ? generarPrioridadAleatoria() : 2;
        Cliente nuevo = new Cliente(siguienteIdCliente++, reloj, prioridad);
        todosLosClientes.add(nuevo);
        cola.agregar(nuevo);
        proximoTiempoLlegada = reloj + generarExponencial(lambda);
    }

    private void procesarMuerte() {
        for (Servidor s : servidores) {
            if (!s.estaLibre() && Math.abs(s.getTiempoFinActual() - reloj) < 1e-9) {
                Cliente atendido = s.liberarYCompletar(reloj);
                if (atendido != null) {
                    clientesAtendidos.add(atendido);
                    totalMuertes++;
                }
            }
        }
    }

    private void despacharColaAServidoresLibres() {
        for (Servidor s : servidores) {
            if (s.estaLibre() && !cola.estaVacia()) {
                Cliente siguiente = cola.extraerSiguiente();
                if (siguiente != null) {
                    s.asignarCliente(siguiente, reloj, generarExponencial(mu));
                }
            }
        }
    }

    private void acumularEstadisticasHasta(double nuevoTiempo) {
        double delta = Math.max(0.0, nuevoTiempo - ultimoTiempoAcumulado);
        if (delta == 0.0) return;

        int enCola = cola.tamanio();
        int enServicio = contarClientesEnServicio();
        int nEstado = enCola + enServicio;

        areaCola += enCola * delta;
        areaSistema += nEstado * delta;
        tiempoPorEstadoN.merge(nEstado, delta, Double::sum);
        ultimoTiempoAcumulado = nuevoTiempo;
    }

    private double obtenerMenorTiempoFinServicio() {
        double min = Double.POSITIVE_INFINITY;
        for (Servidor s : servidores) {
            if (!s.estaLibre() && s.getTiempoFinActual() < min) {
                min = s.getTiempoFinActual();
            }
        }
        return min;
    }

    private int contarClientesEnServicio() {
        int count = 0;
        for (Servidor s : servidores) {
            if (!s.estaLibre()) count++;
        }
        return count;
    }

    private int generarPrioridadAleatoria() {
        double r = random.nextDouble();
        if (r < 0.25) return 1;      // Alta
        if (r < 0.65) return 2;      // Media
        return 3;                    // Baja
    }

    private double generarExponencial(double tasa) {
        return -Math.log(1.0 - random.nextDouble()) / tasa;
    }

    // --- Métricas y proceso de nacimiento y muerte ---
    public double getRho() {
        return lambda / (numServidores * mu);
    }

    public boolean esEstable() {
        return getRho() < 1.0;
    }

    public double getP0() {
        if (reloj <= 0.0) return 1.0;
        return tiempoPorEstadoN.getOrDefault(0, 0.0) / reloj;
    }

    public double getLObservada() {
        return reloj > 0.0 ? areaSistema / reloj : 0.0;
    }

    public double getLqObservada() {
        return reloj > 0.0 ? areaCola / reloj : 0.0;
    }

    public double getWqObservada() {
        if (todosLosClientes.isEmpty()) return 0.0;
        double sumaWq = 0.0;
        for (Cliente c : todosLosClientes) {
            sumaWq += c.getTiempoEsperaCola(reloj);
        }
        return sumaWq / todosLosClientes.size();
    }

    public double getWObservada() {
        if (todosLosClientes.isEmpty()) return 0.0;
        double sumaW = 0.0;
        for (Cliente c : todosLosClientes) {
            sumaW += c.getTiempoEnSistema(reloj);
        }
        return sumaW / todosLosClientes.size();
    }

    public double getTasaNacimientoEfectiva() {
        return reloj > 0.0 ? totalNacimientos / reloj : 0.0;
    }

    public double getTasaMuerteEfectiva() {
        return reloj > 0.0 ? totalMuertes / reloj : 0.0;
    }

    // Comprobación Ley de Little: L_little = lambda_ef * W
    public double getLLittle() {
        return getTasaNacimientoEfectiva() * getWObservada();
    }

    public double getLqLittle() {
        return getTasaNacimientoEfectiva() * getWqObservada();
    }

    // Getters para UI y reporte
    public TipoModelo getModelo() { return modelo; }
    public double getLambda() { return lambda; }
    public double getMu() { return mu; }
    public int getNumServidores() { return numServidores; }
    public double getReloj() { return reloj; }
    public ColaSimulada getCola() { return cola; }
    public List<Servidor> getServidores() { return servidores; }
    public List<Cliente> getClientesAtendidos() { return clientesAtendidos; }
    public List<Cliente> getTodosLosClientes() { return todosLosClientes; }
    public int getTotalNacimientos() { return totalNacimientos; }
    public int getTotalMuertes() { return totalMuertes; }
    public int getEstadoActualN() { return cola.tamanio() + contarClientesEnServicio(); }
    public Map<Integer, Double> getTiempoPorEstadoN() { return tiempoPorEstadoN; }
}