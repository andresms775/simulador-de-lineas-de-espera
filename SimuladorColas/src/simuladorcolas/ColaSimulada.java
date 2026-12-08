package simuladorcolas;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.PriorityQueue;

public class ColaSimulada {

    public enum Disciplina {
        FIFO("FIFO / FCFS (Primero en llegar)"),
        LIFO("LIFO / LCFS (Último en llegar)"),
        PRIORIDAD("Prioridad (Mayor urgencia primero)");

        private final String etiqueta;

        Disciplina(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        @Override
        public String toString() {
            return etiqueta;
        }
    }

    private final Disciplina disciplina;
    private final Deque<Cliente> deque = new ArrayDeque<>();
    private final PriorityQueue<Cliente> colaPrioridad = new PriorityQueue<>(Comparator.naturalOrder());

    public ColaSimulada(Disciplina disciplina) {
        this.disciplina = disciplina;
    }

    public void agregar(Cliente cliente) {
        if (disciplina == Disciplina.PRIORIDAD) {
            colaPrioridad.offer(cliente);
        } else {
            deque.addLast(cliente);
        }
    }

    public Cliente extraerSiguiente() {
        if (estaVacia()) {
            return null;
        }
        return switch (disciplina) {
            case FIFO -> deque.pollFirst();      // Sale el más antiguo (frente)
            case LIFO -> deque.pollLast();       // Sale el más reciente (final)
            case PRIORIDAD -> colaPrioridad.poll(); // Sale el de mayor prioridad
        };
    }

    public boolean estaVacia() {
        return disciplina == Disciplina.PRIORIDAD ? colaPrioridad.isEmpty() : deque.isEmpty();
    }

    public int tamanio() {
        return disciplina == Disciplina.PRIORIDAD ? colaPrioridad.size() : deque.size();
    }

    // Devuelve los clientes en el orden en que serán atendidos (útil para la vista gráfica)
    public List<Cliente> obtenerOrdenAtencion() {
        if (disciplina == Disciplina.PRIORIDAD) {
            List<Cliente> copia = new ArrayList<>(colaPrioridad);
            copia.sort(Comparator.naturalOrder());
            return copia;
        }
        List<Cliente> copia = new ArrayList<>();
        if (disciplina == Disciplina.FIFO) {
            copia.addAll(deque);
        } else {
            var it = deque.descendingIterator();
            while (it.hasNext()) {
                copia.add(it.next());
            }
        }
        return copia;
    }

    public Disciplina getDisciplina() {
        return disciplina;
    }

    public void limpiar() {
        deque.clear();
        colaPrioridad.clear();
    }
}