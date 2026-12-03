package blackjack.juego;

import cartas.Carta;
import java.util.List;

public class BotReglas implements JugadorEstrategia {

    @Override
    public String nombre() {
        return "Bot Programado (Estrategia Básica)";
    }

    @Override
    public boolean tomarSeguro(ManoBJ manoJugador, Carta cartaVisibleBanca) {
        // Sin conteo de cartas, el seguro tiene esperanza matemática negativa
        return false;
    }

    @Override
    public AccionBJ decidirAccion(
            ManoBJ manoJugador,
            Carta cartaVisibleBanca,
            List<AccionBJ> accionesPermitidas
    ) {
        int pts = manoJugador.puntuacion();
        if (pts >= 21) {
            return AccionBJ.PLANTARSE;
        }

        int bancaVal = ManoBJ.valorCarta(cartaVisibleBanca);
        boolean puedeDoblar = accionesPermitidas.contains(AccionBJ.DOBLAR);
        boolean puedeDividir = accionesPermitidas.contains(AccionBJ.DIVIDIR);

        // 1. Pares (Split)
        if (puedeDividir && manoJugador.esPareja()) {
            int valPar = ManoBJ.valorCarta(manoJugador.getCartas().get(0));
            if (debeDividir(valPar, bancaVal)) {
                return AccionBJ.DIVIDIR;
            }
        }

        // 2. Mano suave (As contando como 11)
        if (manoJugador.esSoft()) {
            return decidirSoft(pts, bancaVal, puedeDoblar);
        }

        // 3. Mano dura
        return decidirHard(pts, bancaVal, puedeDoblar);
    }

    private boolean debeDividir(int valPar, int bancaVal) {
        return switch (valPar) {
            case 11, 8 -> true; // Siempre dividir Ases y 8s
            case 10, 5 -> false; // Nunca dividir 10s ni 5s
            case 9 -> (bancaVal >= 2 && bancaVal <= 6) || bancaVal == 8 || bancaVal == 9;
            case 7 -> bancaVal >= 2 && bancaVal <= 7;
            case 6 -> bancaVal >= 2 && bancaVal <= 6;
            case 4 -> bancaVal == 5 || bancaVal == 6;
            case 3, 2 -> bancaVal >= 2 && bancaVal <= 7;
            default -> false;
        };
    }

    private AccionBJ decidirSoft(int pts, int bancaVal, boolean puedeDoblar) {
        if (pts >= 19) {
            return (pts == 19 && bancaVal == 6 && puedeDoblar) ? AccionBJ.DOBLAR : AccionBJ.PLANTARSE;
        }
        if (pts == 18) {
            if (bancaVal >= 3 && bancaVal <= 6 && puedeDoblar) {
                return AccionBJ.DOBLAR;
            }
            if (bancaVal == 2) {
                return puedeDoblar ? AccionBJ.DOBLAR : AccionBJ.PLANTARSE;
            }
            if (bancaVal == 7 || bancaVal == 8) {
                return AccionBJ.PLANTARSE;
            }
            return AccionBJ.PEDIR;
        }
        if (pts == 17) {
            return (bancaVal >= 3 && bancaVal <= 6 && puedeDoblar) ? AccionBJ.DOBLAR : AccionBJ.PEDIR;
        }
        if (pts == 15 || pts == 16) {
            return (bancaVal >= 4 && bancaVal <= 6 && puedeDoblar) ? AccionBJ.DOBLAR : AccionBJ.PEDIR;
        }
        if (pts == 13 || pts == 14) {
            return (bancaVal >= 5 && bancaVal <= 6 && puedeDoblar) ? AccionBJ.DOBLAR : AccionBJ.PEDIR;
        }
        return AccionBJ.PEDIR;
    }

    private AccionBJ decidirHard(int pts, int bancaVal, boolean puedeDoblar) {
        if (pts >= 17) {
            return AccionBJ.PLANTARSE;
        }
        if (pts >= 13 && pts <= 16) {
            return (bancaVal >= 2 && bancaVal <= 6) ? AccionBJ.PLANTARSE : AccionBJ.PEDIR;
        }
        if (pts == 12) {
            return (bancaVal >= 4 && bancaVal <= 6) ? AccionBJ.PLANTARSE : AccionBJ.PEDIR;
        }
        if (pts == 11) {
            return puedeDoblar ? AccionBJ.DOBLAR : AccionBJ.PEDIR;
        }
        if (pts == 10) {
            return (bancaVal >= 2 && bancaVal <= 9 && puedeDoblar) ? AccionBJ.DOBLAR : AccionBJ.PEDIR;
        }
        if (pts == 9) {
            return (bancaVal >= 3 && bancaVal <= 6 && puedeDoblar) ? AccionBJ.DOBLAR : AccionBJ.PEDIR;
        }
        return AccionBJ.PEDIR;
    }
}