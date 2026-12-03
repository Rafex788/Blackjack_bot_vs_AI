package blackjack;

import blackjack.juego.AgenteAPI;
import blackjack.juego.Banca;
import blackjack.juego.BotReglas;
import blackjack.juego.JugadorEstrategia;
import blackjack.juego.ProveedorLLM;
import blackjack.juego.ResultadoSimulacion;
import blackjack.juego.SimuladorBlackjack;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        long semilla = pedirSemilla(scanner, 20261203L);
        int partidasSimuladas = pedirEnteroPositivo(scanner,
                "¿Cuántas partidas simuladas quieres jugar con la misma semilla? [por defecto 15]: ", 15);

        SimuladorBlackjack simulador = new SimuladorBlackjack(new Banca(17), 1.5, true, 4);

        List<JugadorEstrategia> estrategias = new ArrayList<>();
        estrategias.add(new BotReglas());

        String geminiKey = System.getenv("GEMINI_API_KEY");
        if (geminiKey != null && !geminiKey.isBlank()) {
            estrategias.add(new AgenteAPI(ProveedorLLM.GEMINI, geminiKey, "gemini-decision-1", partidasSimuladas));
        } else {
            System.out.println("[Aviso] GEMINI_API_KEY no definida; se omite AgenteAPI (Gemini).");
        }

        String openaiKey = System.getenv("OPENAI_API_KEY");
        if (openaiKey != null && !openaiKey.isBlank()) {
            estrategias.add(new AgenteAPI(ProveedorLLM.OPENAI, openaiKey, "gpt-4o-mini", partidasSimuladas));
        }

        List<ResultadoSimulacion> resultados = new ArrayList<>();

        System.out.printf("%n=== Evaluación conjunta | Semilla: %d | Partidas: %d ===%n",
                semilla, partidasSimuladas);

        for (JugadorEstrategia estrategia : estrategias) {
            try {
                ResultadoSimulacion res = simulador.simular(estrategia, partidasSimuladas, semilla);
                resultados.add(res);
            } catch (RuntimeException ex) {
                System.err.println("Error ejecutando " + estrategia.nombre() + ": " + ex.getMessage());
                if (ex.getCause() != null) {
                    System.err.println("Causa: " + ex.getCause().getMessage());
                }
            }
        }

        System.out.println("\n=== Tabla comparativa (misma semilla y partidas) ===");
        for (ResultadoSimulacion res : resultados) {
            res.imprimir();
        }
    }

    private static long pedirSemilla(Scanner scanner, long porDefecto) {
        System.out.print("Introduce la semilla (long) [por defecto " + porDefecto + "]: ");
        if (!scanner.hasNextLine()) {
            return porDefecto;
        }
        String entrada = scanner.nextLine().trim();
        if (entrada.isEmpty()) {
            return porDefecto;
        }
        try {
            return Long.parseLong(entrada);
        } catch (NumberFormatException e) {
            System.out.println("Semilla no válida; usando " + porDefecto + ".");
            return porDefecto;
        }
    }

    private static int pedirEnteroPositivo(Scanner scanner, String mensaje, int porDefecto) {
        System.out.print(mensaje);
        if (!scanner.hasNextLine()) {
            return porDefecto;
        }
        String entrada = scanner.nextLine().trim();
        if (entrada.isEmpty()) {
            return porDefecto;
        }
        try {
            int valor = Integer.parseInt(entrada);
            if (valor <= 0) {
                System.out.println("Número no válido; usando " + porDefecto + ".");
                return porDefecto;
            }
            return valor;
        } catch (NumberFormatException e) {
            System.out.println("Entrada no numérica; usando " + porDefecto + ".");
            return porDefecto;
        }
    }
}