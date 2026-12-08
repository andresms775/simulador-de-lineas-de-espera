package simuladorcolas;
public class Cliente implements Comparable<Cliente> {
    private final int id;
    private final double tiempoLlegada;
    private final int prioridad; // 1 = Alta, 2 = Media, 3 = Baja (en FIFO/LIFO puede ser 2)

    private double tiempoInicioServicio = -1.0;
    private double tiempoFinServicio = -1.0;

    public Cliente(int id, double tiempoLlegada, int prioridad) {
        this.id = id;
        this.tiempoLlegada = tiempoLlegada;
        this.prioridad = prioridad;
    }

    public void iniciarServicio(double tiempoActual) {
        this.tiempoInicioServicio = tiempoActual;
    }

    public void finalizarServicio(double tiempoActual) {
        this.tiempoFinServicio = tiempoActual;
    }

    public boolean yaInicioServicio() {
        return tiempoInicioServicio >= 0;
    }

    public boolean yaFinalizoServicio() {
        return tiempoFinServicio >= 0;
    }

    // Tiempo esperado en la cola: Wq_i = inicio - llegada
    public double getTiempoEsperaCola(double tiempoReferencia) {
        if (yaInicioServicio()) {
            return Math.max(0.0, tiempoInicioServicio - tiempoLlegada);
        }
        return Math.max(0.0, tiempoReferencia - tiempoLlegada);
    }

    // Duración real del servicio
    public double getTiempoServicio() {
        if (yaInicioServicio() && yaFinalizoServicio()) {
            return Math.max(0.0, tiempoFinServicio - tiempoInicioServicio);
        }
        return 0.0;
    }

    // Tiempo total en el sistema: W_i = fin - llegada (o actual - llegada si aún está dentro)
    public double getTiempoEnSistema(double tiempoReferencia) {
        if (yaFinalizoServicio()) {
            return Math.max(0.0, tiempoFinServicio - tiempoLlegada);
        }
        return Math.max(0.0, tiempoReferencia - tiempoLlegada);
    }

    public int getId() {
        return id;
    }

    public double getTiempoLlegada() {
        return tiempoLlegada;
    }

    public int getPrioridad() {
        return prioridad;
    }

    public double getTiempoInicioServicio() {
        return tiempoInicioServicio;
    }

    public double getTiempoFinServicio() {
        return tiempoFinServicio;
    }

    // Orden natural por prioridad (menor número = mayor prioridad) y desempate por llegada
    @Override
    public int compareTo(Cliente otro) {
        if (this.prioridad != otro.prioridad) {
            return Integer.compare(this.prioridad, otro.prioridad);
        }
        int cmpLlegada = Double.compare(this.tiempoLlegada, otro.tiempoLlegada);
        if (cmpLlegada != 0) {
            return cmpLlegada;
        }
        return Integer.compare(this.id, otro.id);
    }

    @Override
    public String toString() {
        return "C" + id + "(P" + prioridad + ")";
    }
}
