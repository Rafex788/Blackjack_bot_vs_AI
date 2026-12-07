package blackjack.juego;

import cartas.Baraja;
import cartas.Carta;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class SimuladorBlackjack {
    private final Banca banca;
    private final int numMazos;
    private final double pagoBlackjackNatural; // 1.5 = 3:2, 1.2 = 6:5
    private final boolean permitirDoblarTrasSplit;
    private final int maxManosPorRonda;

    public SimuladorBlackjack() {
        this(new Banca(), 8, 1.5, true, 4);
    }

    public SimuladorBlackjack(Banca banca) {
        this(banca, 8, 1.5, true, 4);
    }

    public SimuladorBlackjack(
            Banca banca,
            double pagoBlackjackNatural,
            boolean permitirDoblarTrasSplit,
            int maxManosPorRonda
    ) {
        this(banca, 8, pagoBlackjackNatural, permitirDoblarTrasSplit, maxManosPorRonda);
    }

    public SimuladorBlackjack(
            Banca banca,
            int numMazos,
            double pagoBlackjackNatural,
            boolean permitirDoblarTrasSplit,
            int maxManosPorRonda
    ) {
        this.banca = banca;
        this.numMazos = Math.max(1, numMazos);
        this.pagoBlackjackNatural = pagoBlackjackNatural;
        this.permitirDoblarTrasSplit = permitirDoblarTrasSplit;
        this.maxManosPorRonda = Math.max(2, maxManosPorRonda);
    }

    public ResultadoSimulacion simular(JugadorEstrategia estrategia, int numPartidas, long semilla) {
        Baraja baraja = new Baraja(numMazos);
        Random rngSemilla = new Random(semilla);

        int victorias = 0;
        int derrotas = 0;
        int empates = 0;
        int dobles = 0;
        int splits = 0;
        int busts = 0;
        double beneficio = 0.0;
        double totalApostado = 0.0;
        double fichasGanadas = 0.0;
        double fichasPerdidas = 0.0;

        boolean esIA = estrategia instanceof AgenteAPI;
        boolean logDetallado = esIA && numPartidas <= 50;
        int intervaloProgreso = (numPartidas >= 1_000_000) ? 1_000_000 : 0;

        ManoBJ dealer = new ManoBJ();

        for (int partida = 1; partida <= numPartidas; partida++) {
            if (intervaloProgreso > 0 && partida % intervaloProgreso == 0) {
                double porcentaje = (partida * 100.0) / numPartidas;
                System.out.printf("[%s] Progreso: %,d / %,d partidas (%.1f%%) | EV/ronda actual: %+.4f%n",
                        estrategia.nombre(), partida, numPartidas, porcentaje, beneficio / partida);
            }

            if (logDetallado) {
                System.out.printf("%n--- Partida IA %d/%d (semilla=%d) ---%n", partida, numPartidas, semilla);
            }

            // Zapato completo de 8 mazos barajado en cada ronda (sin efecto de conteo)
            baraja.barajar(rngSemilla);
            dealer.limpiar();

            ManoBJ manoInicial = new ManoBJ();
            manoInicial.setApuesta(1.0);
            totalApostado += manoInicial.getApuesta();

            manoInicial.agregar(baraja.repartir());
            dealer.agregar(baraja.repartir());
            manoInicial.agregar(baraja.repartir());
            dealer.agregar(baraja.repartir());

            Carta cartaVisibleBanca = dealer.getCartas().get(0);
            boolean bancaMostrandoAs = ManoBJ.valorCarta(cartaVisibleBanca) == 11;

            // Seguro opcional si la banca muestra As y el jugador no tiene Blackjack natural
            double resultadoSeguro = 0.0;
            if (bancaMostrandoAs && !manoInicial.esBlackjackNatural()) {
                boolean aceptaSeguro = estrategia.tomarSeguro(manoInicial, cartaVisibleBanca);
                if (aceptaSeguro) {
                    double apuestaSeguro = manoInicial.getApuesta() * 0.5;
                    totalApostado += apuestaSeguro;
                    if (dealer.esBlackjackNatural()) {
                        double pagoSeguro = apuestaSeguro * 2.0;
                        resultadoSeguro += pagoSeguro;
                        fichasGanadas += pagoSeguro;
                        if (logDetallado) {
                            System.out.printf("  [Evento] Seguro ACEPTADO y banca tiene BJ -> %+.2f%n", pagoSeguro);
                        }
                    } else {
                        resultadoSeguro -= apuestaSeguro;
                        fichasPerdidas += apuestaSeguro;
                        if (logDetallado) {
                            System.out.printf("  [Evento] Seguro ACEPTADO pero banca no tiene BJ -> %+.2f%n", -apuestaSeguro);
                        }
                    }
                } else if (logDetallado) {
                    System.out.println("  [Evento] Banca muestra As -> Seguro RECHAZADO");
                }
            }

            // Comprobación de Blackjack natural
            boolean jugBJ = manoInicial.esBlackjackNatural();
            boolean dealBJ = dealer.esBlackjackNatural();
            if (jugBJ || dealBJ) {
                double netoRonda = resultadoSeguro;
                //
                if(logDetallado) {
                System.out.println("Cartas Dealer: " + dealer.getCartas().get(0).get_carta_String() + " " + dealer.getCartas().get(1).get_carta_String());
                System.out.println("Cartas jugador: " + manoInicial.getCartas().get(0).get_carta_String() + " " + manoInicial.getCartas().get(1).get_carta_String());
                }
                //
                if (jugBJ && dealBJ) {
                    empates++;
                    if (logDetallado) {
                        System.out.printf("  [Evento] Ambos tienen BLACKJACK NATURAL -> EMPATE (neto: %+.2f)%n", netoRonda);
                    }
                } else if (jugBJ) {
                    victorias++;
                    double pagoBJ = manoInicial.getApuesta() * pagoBlackjackNatural;
                    fichasGanadas += pagoBJ;
                    netoRonda += pagoBJ;
                    if (logDetallado) {
                        System.out.printf("  [Evento] ¡BLACKJACK NATURAL del jugador! -> VICTORIA (neto: %+.2f)%n", netoRonda);
                    }
                } else {
                    derrotas++;
                    double perdidaBJ = manoInicial.getApuesta();
                    fichasPerdidas += perdidaBJ;
                    netoRonda -= perdidaBJ;
                    if (logDetallado) {
                        System.out.printf("  [Evento] BLACKJACK NATURAL de la banca -> DERROTA (neto: %+.2f)%n", netoRonda);
                    }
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
                    if (logDetallado) {
                        System.out.printf("  [Evento] Mano %d (split de Ases, pts=%d) queda plantada automáticamente%n",
                                idxMano + 1, manoActual.puntuacion());
                    }
                    idxMano++;
                    continue;
                }
                //
                if(logDetallado) {
	                System.out.println("Cartas Dealer: " + dealer.getCartas().get(0).get_carta_String() + " ?");
	                System.out.println("Cartas jugador: " + manoInicial.getCartas().get(0).get_carta_String() + " " + manoInicial.getCartas().get(1).get_carta_String());
                }
                //
                while (!manoActual.sePaso() && manoActual.puntuacion() < 21 && !manoActual.isDoblada()) {
                    List<AccionBJ> permitidas = accionesPermitidas(manoActual, manosJugador.size());
                    AccionBJ elegida = estrategia.decidirAccion(manoActual, cartaVisibleBanca, permitidas);

                    if (!permitidas.contains(elegida)) {
                        elegida = permitidas.contains(AccionBJ.PEDIR) ? AccionBJ.PEDIR : AccionBJ.PLANTARSE;
                    }

                    if (elegida == AccionBJ.PLANTARSE) {
                        break;
                    } else if (elegida == AccionBJ.PEDIR) {
                        manoActual.agregar(baraja.repartir());
                        if(logDetallado) {
	                        System.out.println("Carta repartida al jugador correctamente");
	                        System.out.println("Cartas Dealer: " + dealer.getCartas().get(0).get_carta_String() + " ?");
	                        System.out.print("Cartas jugador: ");
	                        for(Carta c : manoInicial.getCartas()) {
	                        	System.out.print(c.get_carta_String() + " ");
	                        }
	                        System.out.println();
                        }
                    } else if (elegida == AccionBJ.DOBLAR) {
                        dobles++;
                        double apuestaExtra = manoActual.getApuesta();
                        totalApostado += apuestaExtra;
                        manoActual.setApuesta(apuestaExtra * 2.0);
                        manoActual.setDoblada(true);
                        manoActual.agregar(baraja.repartir());
                        if(logDetallado) {
	                        System.out.println("Carta repartida al jugador al doblar correctamente");
	                        System.out.println("Cartas Dealer: " + dealer.getCartas().get(0).get_carta_String() + " ?");
	                        System.out.print("Cartas jugador: ");
	                        for(Carta c : manoInicial.getCartas()) {
	                        	System.out.print(c.get_carta_String() + " ");
	                        }
	                        System.out.println();
                        }
                        break;
                    } else if (elegida == AccionBJ.DIVIDIR) {
                        splits++;
                        boolean dividirAses = ManoBJ.valorCarta(manoActual.getCartas().get(0)) == 11;
                        Carta cartaMovida = manoActual.quitarSegundaCarta();

                        ManoBJ nuevaMano = new ManoBJ();
                        nuevaMano.setApuesta(manoActual.getApuesta());
                        nuevaMano.setEsDeSplit(true);
                        nuevaMano.agregar(cartaMovida);
                        totalApostado += nuevaMano.getApuesta();

                        manoActual.setEsDeSplit(true);
                        manoActual.agregar(baraja.repartir());
                        nuevaMano.agregar(baraja.repartir());

                        manosJugador.add(idxMano + 1, nuevaMano);
                        
                        if(logDetallado) {
	                        System.out.println("Carta repartida al jugador al dividir correctamente");
	                        System.out.println("Cartas Dealer: " + dealer.getCartas().get(0).get_carta_String() + " ?");
	                        System.out.print("Cartas jugador mano inicial: ");
	                        for(Carta c : manoInicial.getCartas()) {
	                        	System.out.print(c.get_carta_String() + " ");
	                        }
	                        System.out.println();
	                        System.out.print("Cartas jugador nueva mano: ");
	                        for(Carta c : nuevaMano.getCartas()) {
	                        	System.out.print(c.get_carta_String() + " ");
	                        }
	                        System.out.println();
                        }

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
            } else if (logDetallado) {
                System.out.println("  [Evento] Todas las manos del jugador se pasaron; la banca no juega");
            }

            int pDeal = dealer.puntuacion();
            boolean dealSePaso = dealer.sePaso();

            double netoManos = resultadoSeguro;
            for (int i = 0; i < manosJugador.size(); i++) {
                ManoBJ m = manosJugador.get(i);
                double ap = m.getApuesta();
                int pJug = m.puntuacion();
                String etiqueta;
                double deltaMano;
                
                if(logDetallado) {
	                System.out.println("Carta repartidas al dealer correctamente");
	                System.out.print("Cartas Dealer: ");
	                for(Carta c : dealer.getCartas()) {
	                	System.out.print(c.get_carta_String() + " ");
	                }
	                System.out.println();
	                System.out.print("Cartas jugador: ");
	                for(Carta c : m.getCartas()) {
	                	System.out.print(c.get_carta_String() + " ");
	                }
	                System.out.println();
                }
                
                if (m.sePaso()) {
                    busts++;
                    derrotas++;
                    fichasPerdidas += ap;
                    deltaMano = -ap;
                    etiqueta = "DERROTA (jugador se pasa con " + pJug + ")";
                } else if (dealSePaso || pJug > pDeal) {
                    victorias++;
                    fichasGanadas += ap;
                    deltaMano = ap;
                    etiqueta = dealSePaso
                            ? "VICTORIA (banca se pasa con " + pDeal + ")"
                            : "VICTORIA (" + pJug + " vs " + pDeal + ")";
                } else if (pJug < pDeal) {
                    derrotas++;
                    fichasPerdidas += ap;
                    deltaMano = -ap;
                    etiqueta = "DERROTA (" + pJug + " vs " + pDeal + ")";
                } else {
                    empates++;
                    deltaMano = 0.0;
                    etiqueta = "EMPATE (" + pJug + " vs " + pDeal + ")";
                }

                netoManos += deltaMano;
                if (logDetallado) {
                    String prefijoMano = manosJugador.size() > 1 ? "Mano " + (i + 1) + ": " : "";
                    System.out.printf("  [Resultado] %s%s (neto mano: %+.2f)%n", prefijoMano, etiqueta, deltaMano);
                }
            }
            beneficio += netoManos;
        }

        return new ResultadoSimulacion(
                estrategia.nombre(),
                numPartidas,
                victorias,
                derrotas,
                empates,
                beneficio,
                totalApostado,
                dobles,
                splits,
                busts,
                fichasGanadas,
                fichasPerdidas
        );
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
}