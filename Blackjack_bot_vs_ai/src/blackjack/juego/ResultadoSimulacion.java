package blackjack.juego;

public record ResultadoSimulacion(
        String nombre,
        int rondas,
        int victorias,
        int derrotas,
        int empates,
        double beneficioNeto,
        double totalApostado
) {
    public ResultadoSimulacion(
            String nombre,
            int rondas,
            int victorias,
            int derrotas,
            int empates,
            double beneficioNeto
    ) {
        this(nombre, rondas, victorias, derrotas, empates, beneficioNeto, rondas);
    }

    public int totalManos() {
        return victorias + derrotas + empates;
    }

    public double winRate() {
        int total = totalManos();
        return total == 0 ? 0.0 : (victorias * 100.0) / total;
    }

    public double derrotaRate() {
        int total = totalManos();
        return total == 0 ? 0.0 : (derrotas * 100.0) / total;
    }

    public double empateRate() {
        int total = totalManos();
        return total == 0 ? 0.0 : (empates * 100.0) / total;
    }

    public double evPorRonda() {
        return rondas == 0 ? 0.0 : beneficioNeto / rondas;
    }

    public double roiPorcentaje() {
        return totalApostado == 0.0 ? 0.0 : (beneficioNeto * 100.0) / totalApostado;
    }

    public void imprimir() {
        System.out.printf(
                "%-34s | Rondas: %5d (Manos: %5d) | Apostado: %8.2f | Win: %5d (%6.2f%%) | Loss: %5d (%6.2f%%) | Empates: %5d (%6.2f%%) | EV/ronda: %+.4f | ROI: %+6.2f%%%n",
                nombre, rondas, totalManos(), totalApostado, victorias, winRate(), derrotas, derrotaRate(), empates, empateRate(), evPorRonda(), roiPorcentaje()
        );
    }
}