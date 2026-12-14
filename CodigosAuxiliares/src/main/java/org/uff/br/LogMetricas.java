package org.uff.br;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class LogMetricas {
    private static final Map<String, List<Map<String, Object>>> logMap = new ConcurrentHashMap<>();
    private static final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public static void registrar(String questaoKey, Object dados) {
        logMap.computeIfAbsent(questaoKey, k -> new CopyOnWriteArrayList<>())
                .add(Map.of(
                        "timestamp", LocalDateTime.now().toString(),
                        "dados", dados
                ));
    }

    public static void salvar() {
        if (logMap.isEmpty()) {
            System.out.println("\n[LOG] Nenhum dado coletado para salvar.");
            return;
        }

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));

        logMap.forEach((questao, lista) -> {
            try {
                String nomeArquivo = "metricas_" + questao + "_" + timestamp + ".json";
                mapper.writeValue(new File(nomeArquivo), lista);
                System.out.println("[LOG] Arquivo gerado: " + nomeArquivo + " (" + lista.size() + " entradas)");
            } catch (Exception e) {
                System.err.println("[ERRO] Falha ao salvar " + questao + ": " + e.getMessage());
            }
        });
    }
}
