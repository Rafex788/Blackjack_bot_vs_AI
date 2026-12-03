package blackjack.juego;

public record ResultadoSimulacion(
        String nombre,
        int manos,
        int victorias,
        int derrotas,
        int empates,
        double beneficioNeto
) {
    public double winRate() {
        return manos == 0 ? 0.0 : (victorias * 100.0) / manos;
    }

    public double evPorMano() {
        return manos == 0 ? 0.0 : beneficioNeto / manos;
    }

    public void imprimir() {
        System.out.printf("%-34s | Manos: %6d | Win: %6.2f%% | Empates: %6d | EV/mano: %+.4f%n",
                nombre, manos, winRate(), empates, evPorMano());
    }
}