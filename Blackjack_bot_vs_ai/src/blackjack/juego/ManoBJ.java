package blackjack.juego;

import cartas.Carta;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ManoBJ {
    private final List<Carta> cartas = new ArrayList<>();
    private double apuesta = 1.0;
    private boolean esDeSplit = false;
    private boolean doblada = false;

    public void limpiar() {
        cartas.clear();
        apuesta = 1.0;
        esDeSplit = false;
        doblada = false;
    }

    public void agregar(Carta c) {
        cartas.add(c);
    }

    public List<Carta> getCartas() {
        return Collections.unmodifiableList(cartas);
    }

    public int numCartas() {
        return cartas.size();
    }

    public double getApuesta() {
        return apuesta;
    }

    public void setApuesta(double apuesta) {
        this.apuesta = apuesta;
    }

    public boolean isEsDeSplit() {
        return esDeSplit;
    }

    public void setEsDeSplit(boolean esDeSplit) {
        this.esDeSplit = esDeSplit;
    }

    public boolean isDoblada() {
        return doblada;
    }

    public void setDoblada(boolean doblada) {
        this.doblada = doblada;
    }

    public int puntuacion() {
        int total = 0;
        int ases = 0;
        for (Carta c : cartas) {
            int val = valorCarta(c);
            total += val;
            if (val == 11) {
                ases++;
            }
        }
        while (total > 21 && ases > 0) {
            total -= 10;
            ases--;
        }
        return total;
    }

    public boolean esSoft() {
        int total = 0;
        int ases = 0;
        for (Carta c : cartas) {
            int val = valorCarta(c);
            total += val;
            if (val == 11) {
                ases++;
            }
        }
        while (total > 21 && ases > 0) {
            total -= 10;
            ases--;
        }
        return ases > 0;
    }

    public boolean sePaso() {
        return puntuacion() > 21;
    }

    public boolean esBlackjackNatural() {
        return !esDeSplit && cartas.size() == 2 && puntuacion() == 21;
    }

    public boolean esPareja() {
        if (cartas.size() != 2) {
            return false;
        }
        return valorCarta(cartas.get(0)) == valorCarta(cartas.get(1));
    }

    public Carta quitarSegundaCarta() {
        if (cartas.size() < 2) {
            throw new IllegalStateException("No hay segunda carta para dividir");
        }
        return cartas.remove(1);
    }

    public static int valorCarta(Carta c) {
        String s = c.get_carta_String().toUpperCase();
        if (s.startsWith("A") || s.contains("AS")) {
            return 11;
        }
        if (s.startsWith("K") || s.startsWith("Q") || s.startsWith("J") || s.startsWith("10")
                || s.contains("REY") || s.contains("REINA") || s.contains("JOTA") || s.contains("10")) {
            return 10;
        }
        for (int n = 9; n >= 2; n--) {
            if (s.contains(String.valueOf(n))) {
                return n;
            }
        }
        return 10;
    }

    @Override
    public String toString() {
        return cartas + " (" + puntuacion() + (esSoft() ? " soft" : "") + ")";
    }
}