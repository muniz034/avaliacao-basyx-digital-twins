package org.uff.br;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

public class Q4_RecursosComputacionais {

    // Lista atualizada com todos os seus microserviços BaSyx
    private static final String[] CONTAINERS = {"aas-registry", "sm-registry", "aas-env", "databridge"};
    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        System.out.println("=== Q4: Monitor de Recursos Computacionais (Multi-Container) Iniciado ===");
        int duracaoSegundos = args.length > 0 ? Integer.parseInt(args[0]) : 60;
        Runtime.getRuntime().addShutdownHook(new Thread(LogMetricas::salvar));
        monitorar(duracaoSegundos);
    }

    public static void monitorar(int duracaoSegundos) {
        try {
            // Construímos o comando dinamicamente para os 4 containers
            String cmd = "docker stats " + String.join(" ", CONTAINERS) + " --no-stream --format {{.Name}},{{.CPUPerc}},{{.MemUsage}}";

            long fim = System.currentTimeMillis() + duracaoSegundos * 1000L;
            while (System.currentTimeMillis() < fim) {
                Process process = Runtime.getRuntime().exec(cmd);
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        processarLinha(line);
                    }
                }
                Thread.sleep(1000); // Coleta a cada 1 segundo
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void processarLinha(String line) {
        try {
            String[] parts = line.split(",");
            if (parts.length < 3) return;

            String container = parts[0];
            String cpu = parts[1].replace("%", "").trim();
            String mem = parts[2].split("/")[0].trim(); // Pega apenas a memória usada

            Map<String, Object> metricas = new HashMap<>();
            metricas.put("container", container);
            metricas.put("cpu_percent", cpu);
            metricas.put("mem_usage", mem);
            metricas.put("timestamp", LocalDateTime.now().format(formatter));

            LogMetricas.registrar("Q4_Recursos", metricas);
            System.out.printf("[%s] %s | CPU: %s%% | Mem: %s\n", LocalTime.now(), container, cpu, mem);
        } catch (Exception e) {
            // Silencioso
        }
    }
}
