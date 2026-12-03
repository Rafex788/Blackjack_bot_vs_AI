package blackjack.juego;

import cartas.Baraja;
import cartas.Carta;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class SimuladorBlackjack {
    private final Banca banca;
    private final double pagoBlackjackNatural; // 1.5 = 3:2, 1.2 = 6:5
    private final boolean permitirDoblarTrasSplit;
    private final int maxManosPorRonda;

    public SimuladorBlackjack() {
        this(new Banca(), 1.5, true, 4);
    }

    public SimuladorBlackjack(Banca banca) {
        this(banca, 1.5, true, 4);
    }

    public SimuladorBlackjack(
            Banca banca,
            double pagoBlackjackNatural,
            boolean permitirDoblarTrasSplit,
            int maxManosPorRonda
    ) {
        this.banca = banca;
        this.pagoBlackjackNatural = pagoBlackjackNatural;
        this.permitirDoblarTrasSplit = permitirDoblarTrasSplit;
        this.maxManosPorRonda = Math.max(2, maxManosPorRonda);
    }

    public ResultadoSimulacion simular(JugadorEstrategia estrategia, int numPartidas, long semilla) {
        Baraja baraja = new Baraja();
        Random rngSemilla = new Random(semilla);
        baraja.barajar(rngSemilla.nextLong());

        int victorias = 0;
        int derrotas = 0;
        int empates = 0;
        double beneficio = 0.0;

        ManoBJ dealer = new ManoBJ();

        for (int partida = 1; partida <= numPartidas; partida++) {
            if (estrategia instanceof AgenteAPI) {
                System.out.printf("%n--- Partida IA %d/%d (semilla=%d) ---%n", partida, numPartidas, semilla);
            }

            baraja = asegurarCartas(baraja, rngSemilla, 12);
            dealer.limpiar();

            ManoBJ manoInicial = new ManoBJ();
            manoInicial.setApuesta(1.0);
            manoInicial.agregar(repartirSeguro(baraja, rngSemilla));
            dealer.agregar(repartirSeguro(baraja, rngSemilla));
            manoInicial.agregar(repartirSeguro(baraja, rngSemilla));
            dealer.agregar(repartirSeguro(baraja, rngSemilla));

            Carta cartaVisibleBanca = dealer.getCartas().get(0);
            boolean bancaMostrandoAs = ManoBJ.valorCarta(cartaVisibleBanca) == 11;

            // Seguro opcional si la banca muestra As y el jugador no tiene Blackjack natural
            double resultadoSeguro = 0.0;
            if (bancaMostrandoAs && !manoInicial.esBlackjackNatural()) {
                boolean aceptaSeguro = estrategia.tomarSeguro(manoInicial, cartaVisibleBanca);
                if (aceptaSeguro) {
                    double apuestaSeguro = manoInicial.getApuesta() * 0.5;
                    if (dealer.esBlackjackNatural()) {
                        resultadoSeguro += apuestaSeguro * 2.0;
                    } else {
                        resultadoSeguro -= apuestaSeguro;
                    }
                }
            }

            // Comprobación de Blackjack natural
            boolean jugBJ = manoInicial.esBlackjackNatural();
            boolean dealBJ = dealer.esBlackjackNatural();
            if (jugBJ || dealBJ) {
                double netoRonda = resultadoSeguro;
                if (jugBJ && dealBJ) {
                    empates++;
                } else if (jugBJ) {
                    victorias++;
                    netoRonda += manoInicial.getApuesta() * pagoBlackjackNatural;
                } else {
                    derrotas++;
                    netoRonda -= manoInicial.getApuesta();
                }
                beneficio += netoRonda;
                continue;
            }

            // Turno del jugador (puede generar varias manos si hace SPLIT)
            List<ManoBJ> manosJugador = new ArrayList<>();
            manosJugador.add(manoInicial);

            int idxMano = 0;
            while (idxMano < manosJugador.size()) {
                ManoBJ manoActual = manosJugador.get(idxMano);
                boolean splitDeAses = manoActual.isEsDeSplit()
                        && manoActual.numCartas() == 2
                        && ManoBJ.valorCarta(manoActual.getCartas().get(0)) == 11;

                if (splitDeAses) {
                    idxMano++;
                    continue;
                }

                while (!manoActual.sePaso() && manoActual.puntuacion() < 21 && !manoActual.isDoblada()) {
                    List<AccionBJ> permitidas = accionesPermitidas(manoActual, manosJugador.size());
                    AccionBJ elegida = estrategia.decidirAccion(manoActual, cartaVisibleBanca, permitidas);

                    if (!permitidas.contains(elegida)) {
                        elegida = permitidas.contains(AccionBJ.PEDIR) ? AccionBJ.PEDIR : AccionBJ.PLANTARSE;
                    }

                    if (elegida == AccionBJ.PLANTARSE) {
                        break;
                    } else if (elegida == AccionBJ.PEDIR) {
                        manoActual.agregar(repartirSeguro(baraja, rngSemilla));
                    } else if (elegida == AccionBJ.DOBLAR) {
                        manoActual.setApuesta(manoActual.getApuesta() * 2.0);
                        manoActual.setDoblada(true);
                        manoActual.agregar(repartirSeguro(baraja, rngSemilla));
                        break;
                    } else if (elegida == AccionBJ.DIVIDIR) {
                        boolean dividirAses = ManoBJ.valorCarta(manoActual.getCartas().get(0)) == 11;
                        Carta cartaMovida = manoActual.quitarSegundaCarta();

                        ManoBJ nuevaMano = new ManoBJ();
                        nuevaMano.setApuesta(manoActual.getApuesta());
                        nuevaMano.setEsDeSplit(true);
                        nuevaMano.agregar(cartaMovida);

                        manoActual.setEsDeSplit(true);
                        manoActual.agregar(repartirSeguro(baraja, rngSemilla));
                        nuevaMano.agregar(repartirSeguro(baraja, rngSemilla));

                        manosJugador.add(idxMano + 1, nuevaMano);

                        if (dividirAses) {
                            manoActual.setDoblada(true);
                            nuevaMano.setDoblada(true);
                            break;
                        }
                    }
                }
                idxMano++;
            }

            // Si todas las manos del jugador se pasaron, la banca no necesita jugar
            boolean algunaManoViva = false;
            for (ManoBJ m : manosJugador) {
                if (!m.sePaso()) {
                    algunaManoViva = true;
                    break;
                }
            }

            if (algunaManoViva) {
                banca.jugarTurno(dealer, baraja);
            }

            int pDeal = dealer.puntuacion();
            boolean dealSePaso = dealer.sePaso();

            double netoManos = resultadoSeguro;
            for (ManoBJ m : manosJugador) {
                double ap = m.getApuesta();
                if (m.sePaso()) {
                    derrotas++;
                    netoManos -= ap;
                } else if (dealSePaso || m.puntuacion() > pDeal) {
                    victorias++;
                    netoManos += ap;
                } else if (m.puntuacion() < pDeal) {
                    derrotas++;
                    netoManos -= ap;
                } else {
                    empates++;
                }
            }
            beneficio += netoManos;
        }

        return new ResultadoSimulacion(estrategia.nombre(), numPartidas, victorias, derrotas, empates, beneficio);
    }

    private List<AccionBJ> accionesPermitidas(ManoBJ mano, int totalManosActivas) {
        List<AccionBJ> lista = new ArrayList<>();
        lista.add(AccionBJ.PEDIR);
        lista.add(AccionBJ.PLANTARSE);

        boolean primerasDosCartas = mano.numCartas() == 2 && !mano.isDoblada();
        if (primerasDosCartas && (!mano.isEsDeSplit() || permitirDoblarTrasSplit)) {
            lista.add(AccionBJ.DOBLAR);
        }

        if (primerasDosCartas && mano.esPareja() && totalManosActivas < maxManosPorRonda) {
            lista.add(AccionBJ.DIVIDIR);
        }

        return lista;
    }

    private static Baraja asegurarCartas(Baraja baraja, Random rng, int minimo) {
        if (baraja.cartasRestantes() < minimo) {
            baraja.reiniciar();
            baraja.barajar(rng.nextLong());
        }
        return baraja;
    }

    private static Carta repartirSeguro(Baraja baraja, Random rng) {
        if (baraja.cartasRestantes() == 0) {
            baraja.reiniciar();
            baraja.barajar(rng.nextLong());
        }
        return baraja.repartir();
    }
}