package blackjack.juego;

import cartas.Baraja;

public class Banca {
    private final int limitePlantarse;

    public Banca() {
        this(17);
    }

    public Banca(int limitePlantarse) {
        this.limitePlantarse = limitePlantarse;
    }

    public void jugarTurno(ManoBJ manoBanca, Baraja baraja) {
        while (manoBanca.puntuacion() < limitePlantarse) {
            if (baraja.cartasRestantes() == 0) {
                baraja.reiniciar();
                baraja.barajar();
            }
            manoBanca.agregar(baraja.repartir());
        }
    }
}