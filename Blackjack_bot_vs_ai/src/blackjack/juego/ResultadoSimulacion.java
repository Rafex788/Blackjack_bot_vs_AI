package blackjack.juego;

public record ResultadoSimulacion(
        String nombre,
        int rondas,
        int victorias,
        int derrotas,
        int empates,
        double beneficioNeto,
        double totalApostado,
        int dobles,
        int splits,
        int busts,
        double fichasGanadas,
        double fichasPerdidas
) {
    public ResultadoSimulacion(
            String nombre,
            int rondas,
            int victorias,
            int derrotas,
            int empates,
            double beneficioNeto
    ) {
        this(nombre, rondas, victorias, derrotas, empates, beneficioNeto, rondas, 0, 0, 0, 0.0, 0.0);
    }

    public ResultadoSimulacion(
            String nombre,
            int rondas,
            int victorias,
            int derrotas,
            int empates,
            double beneficioNeto,
            double totalApostado
    ) {
        this(nombre, rondas, victorias, derrotas, empates, beneficioNeto, totalApostado, 0, 0, 0, 0.0, 0.0);
    }

    public ResultadoSimulacion(
            String nombre,
            int rondas,
            int victorias,
            int derrotas,
            int empates,
            double beneficioNeto,
            double totalApostado,
            int dobles,
            int splits,
            int busts
    ) {
        this(nombre, rondas, victorias, derrotas, empates, beneficioNeto, totalApostado, dobles, splits, busts, 0.0, 0.0);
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
                "%-34s | Rondas: %6d (Manos: %6d) | Apostado: %10.2f | Ganadas: %10.2f | Perdidas: %10.2f | Win: %6d (%6.2f%%) | Loss: %6d (%6.2f%%) | Empates: %6d (%6.2f%%) | Dobles: %6d | Splits: %6d | Busts: %6d | EV/ronda: %+.4f | ROI: %+6.2f%%%n",
                nombre,
                rondas,
                totalManos(),
                totalApostado,
                fichasGanadas,
                fichasPerdidas,
                victorias,
                winRate(),
                derrotas,
                derrotaRate(),
                empates,
                empateRate(),
                dobles,
                splits,
                busts,
                evPorRonda(),
                roiPorcentaje()
        );
    }
}