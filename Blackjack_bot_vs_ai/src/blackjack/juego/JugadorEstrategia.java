package blackjack.juego;

import cartas.Carta;
import java.util.List;

public interface JugadorEstrategia {
    String nombre();

    AccionBJ decidirAccion(
            ManoBJ manoJugador,
            Carta cartaVisibleBanca,
            List<AccionBJ> accionesPermitidas
    );

    default boolean tomarSeguro(ManoBJ manoJugador, Carta cartaVisibleBanca) {
        return false;
    }
}