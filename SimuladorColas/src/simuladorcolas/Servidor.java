package simuladorcolas; 
public class Servidor {
    private final int id;
    private Cliente clienteActual;
    private double tiempoFinActual;

    public Servidor(int id) {
        this.id = id;
        this.clienteActual = null;
        this.tiempoFinActual = -1.0;
    }

    public boolean estaLibre() {
        return clienteActual == null;
    }

    public void asignarCliente(Cliente cliente, double tiempoActual, double duracionServicio) {
        this.clienteActual = cliente;
        this.tiempoFinActual = tiempoActual + duracionServicio;
        cliente.iniciarServicio(tiempoActual);
    }

    public Cliente liberarYCompletar(double tiempoActual) {
        if (clienteActual == null) {
            return null;
        }
        Cliente atendido = this.clienteActual;
        atendido.finalizarServicio(tiempoActual);
        this.clienteActual = null;
        this.tiempoFinActual = -1.0;
        return atendido;
    }

    public int getId() {
        return id;
    }

    public Cliente getClienteActual() {
        return clienteActual;
    }

    public double getTiempoFinActual() {
        return tiempoFinActual;
    }
}