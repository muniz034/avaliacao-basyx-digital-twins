package org.uff.br;

import org.eclipse.paho.client.mqttv3.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import com.fasterxml.jackson.databind.ObjectMapper;

public class Q2_1_SincronizacaoEntrada {
    private static final AtomicInteger totalLidas = new AtomicInteger(0);
    private static final ObjectMapper mapper = new ObjectMapper();
    private static final Map<String, Long> temposSaidaOriginal = new ConcurrentHashMap<>();
    private static final DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private static final String BROKER_URL = "tcp://192.168.100.5:1883";
    private static final String TOPICO_ESP32 = "esp32/telemetria";

    private static final String[] TOPICOS_AAS = {
            "sm-repository/sm-repo/submodels/aHR0cHM6Ly91ZmYuYnIvaWRzL3NtL09wZXJhdGlvbmFsRGF0YQ/submodelElements/HumidityAvg/updated",
            "sm-repository/sm-repo/submodels/aHR0cHM6Ly91ZmYuYnIvaWRzL3NtL09wZXJhdGlvbmFsRGF0YQ/submodelElements/WifiRSSI/updated",
            "sm-repository/sm-repo/submodels/aHR0cHM6Ly91ZmYuYnIvaWRzL3NtL09wZXJhdGlvbmFsRGF0YQ/submodelElements/TemperatureAvg/updated"
    };

    // 30 disparos do ESP32 x 3 variáveis processadas = 90 amostras
    private static final int MAX_AMOSTRAS = 90;

    public static void main(String[] args) {
        try {
            System.out.println("=== Monitor de Latência Q2.1 Iniciado ===");

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n[SISTEMA] Encerrando e salvando logs...");
                LogMetricas.salvar();
            }));

            iniciar();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void iniciar() throws Exception {
        MqttClient client = new MqttClient(BROKER_URL, "Java_Q21_" + MqttClient.generateClientId());
        MqttConnectOptions options = new MqttConnectOptions();
        options.setCleanSession(true);
        client.connect(options);

        System.out.println("[SISTEMA] Conectado ao MQTT. Aguardando telemetria física do ESP32...");

        // Inscreve no tópico bruto do ESP32
        client.subscribe(TOPICO_ESP32, (topic, message) -> {
            long tsChegouNoBroker = System.currentTimeMillis();

            // Atribui a hora exata da chegada no broker às 3 variáveis
            temposSaidaOriginal.put("TemperatureAvg", tsChegouNoBroker);
            temposSaidaOriginal.put("HumidityAvg", tsChegouNoBroker);
            temposSaidaOriginal.put("WifiRSSI", tsChegouNoBroker);

            System.out.printf("\n[%s] [IN] Telemetria MQTT detectada.", LocalTime.now().format(timeFormatter));
        });

        // Inscreve nos tópicos de evento do BaSyx
        for (String topicoAAS : TOPICOS_AAS) {
            client.subscribe(topicoAAS, (topic, message) -> {
                long tsSaiuDoBasyx = System.currentTimeMillis();

                try {
                    Map<String, Object> data = mapper.readValue(message.getPayload(), Map.class);
                    Object idShortObj = data.get("idShort");

                    if (idShortObj != null) {
                        String idShort = idShortObj.toString();

                        if (temposSaidaOriginal.containsKey(idShort)) {
                            long t0 = temposSaidaOriginal.remove(idShort);
                            long latenciaIn = tsSaiuDoBasyx - t0;

                            int cont = totalLidas.incrementAndGet();

                            System.out.printf("\n[%s] [OUT] API atualizou %s | Latência Interna: %d ms",
                                    LocalTime.now().format(timeFormatter), idShort, latenciaIn);

                            Map<String, Object> metricas = new HashMap<>();
                            metricas.put("idShort", idShort);
                            metricas.put("latencia_in_ms", latenciaIn);
                            LogMetricas.registrar("Q2_1", metricas);

                            if (cont >= MAX_AMOSTRAS) {
                                System.out.println("\n\n[SISTEMA] Bateria concluída (" + MAX_AMOSTRAS + " amostras).");
                                System.exit(0);
                            }
                        }
                    }
                } catch (Exception e) {}
            });
        }
    }
}
