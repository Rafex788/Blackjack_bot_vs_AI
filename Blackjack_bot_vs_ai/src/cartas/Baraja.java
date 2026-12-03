package cartas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

public class Baraja {
    private final ArrayList<Carta> cartas;
    private final int numMazos;
    private int indiceActual;

    public Baraja() {
        this(1);
    }

    public Baraja(int numMazos) {
        this.numMazos = Math.max(1, numMazos);
        this.cartas = new ArrayList<>(52 * this.numMazos);
        reiniciar();
    }

    public void barajar() {
        Collections.shuffle(cartas);
        indiceActual = 0;
    }

    public void barajar(long semilla) {
        Collections.shuffle(cartas, new Random(semilla));
        indiceActual = 0;
    }

    public void barajar(Random rng) {
        Collections.shuffle(cartas, rng);
        indiceActual = 0;
    }

    public Carta repartir() {
        if (indiceActual >= cartas.size()) {
            throw new IllegalStateException("No quedan cartas en la baraja");
        }
        return cartas.get(indiceActual++);
    }

    public boolean eliminar(Carta carta) {
        for (int i = indiceActual; i < cartas.size(); i++) {
            if (cartas.get(i).get_valor() == carta.get_valor() &&
                cartas.get(i).get_palo() == carta.get_palo()) {
                cartas.remove(i);
                return true;
            }
        }
        return false;
    }

    public void reiniciar() {
        cartas.clear();
        String[] valores = {"A", "K", "Q", "J", "T", "9", "8", "7", "6", "5", "4", "3", "2"};
        String[] palos = {"h", "d", "c", "s"};
        for (int m = 0; m < numMazos; m++) {
            for (String v : valores) {
                for (String p : palos) {
                    cartas.add(new Carta(v + p));
                }
            }
        }
        indiceActual = 0;
    }

    public static Baraja crearSinCartas(ArrayList<Carta> excluidas) {
        Baraja b = new Baraja();
        for (Carta excl : excluidas) {
            b.eliminar(excl);
        }
        return b;
    }

    public int cartasRestantes() {
        return cartas.size() - indiceActual;
    }

    public ArrayList<Carta> getCartasRestantes() {
        return new ArrayList<>(cartas.subList(indiceActual, cartas.size()));
    }
}