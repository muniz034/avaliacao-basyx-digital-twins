package org.uff.br;

import org.eclipse.paho.client.mqttv3.*;
import java.net.URL;
import java.net.Socket;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class Q2_2_SincronizacaoSaida {
    private static final String BROKER_URL = "tcp://192.168.100.5:1883";

    // Fila onde o DataBridge publica os comandos (mesma fila que o ESP32 lê)
    private static final String TOPICO_DATABRIDGE = "sensor/led/cmd";

    private static final DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private static final Map<String, AtomicInteger> contadoresIndividuais = new ConcurrentHashMap<>();
    private static final Map<String, Long> temposEnvio = new ConcurrentHashMap<>();

    private static final String URL_BASE = "http://localhost:8081/submodels/aHR0cHM6Ly91ZmYuYnIvaWRzL3NtL09wZXJhdGlvbmFsRGF0YQ/submodel-elements/";
    private static final String URL_SUFIXO = "/$value";
    private static final String[] LEDS = {"LedRed1", "LedRed2", "LedRed3"};

    public static void main(String[] args) {
        try {
            System.out.println("=== Q2.2: Isolamento do Middleware (HTTP IN -> BaSyx -> MQTT OUT) ===");

            for (String id : LEDS) {
                contadoresIndividuais.put(id, new AtomicInteger(0));
            }

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n\n[SISTEMA] Salvando logs de saída...");
                LogMetricas.salvar();
            }));

            iniciar();
            Thread.currentThread().join();
        } catch (Exception e) { e.printStackTrace(); }
    }

    public static void iniciar() throws Exception {
        MqttClient client = new MqttClient(BROKER_URL, "Java_Isolamento_" + MqttClient.generateClientId());
        MqttConnectOptions options = new MqttConnectOptions();
        options.setCleanSession(true);
        client.connect(options);

        System.out.println("[SISTEMA] Conectado ao MQTT. Escutando a saída do DataBridge em: " + TOPICO_DATABRIDGE);

        client.subscribe(TOPICO_DATABRIDGE, (topic, message) -> {
            long tsRecvMqtt = System.currentTimeMillis();
            String payload = new String(message.getPayload());

            // Verifica qual LED foi atualizado dentro do payload JSON publicado pelo DataBridge
            for (String ledId : LEDS) {
                if (payload.contains(ledId) && temposEnvio.containsKey(ledId)) {
                    long tStart = temposEnvio.remove(ledId);
                    long latenciaBaSyx = tsRecvMqtt - tStart;

                    int seqIndividual = contadoresIndividuais.get(ledId).incrementAndGet();

                    System.out.printf("[%s] [MQTT RCV] DataBridge publicou %s (#%d) | Atraso Middleware: %d ms\n",
                            LocalTime.now().format(timeFormatter), ledId, seqIndividual, latenciaBaSyx);

                    Map<String, Object> metricas = new HashMap<>();
                    metricas.put("idShort", ledId);
                    metricas.put("latencia_basyx_ms", latenciaBaSyx);
                    metricas.put("sequencia_individual", seqIndividual);
                    LogMetricas.registrar("Q2_2_Isolado", metricas);

                    imprimirStatusGeral();
                }
            }
        });

        new Thread(() -> {
            boolean estado = true;
            int maxRequisicoesPorLed = 30;

            for (int i = 0; i < maxRequisicoesPorLed; i++) {
                try {
                    for (String id : LEDS) {
                        String url = URL_BASE + id + URL_SUFIXO;
                        temposEnvio.put(id, System.currentTimeMillis());

                        System.out.printf("\n[%s] [HTTP CMD] Enviando comando API para %s -> %b (Iteração %d/%d)\n",
                                LocalTime.now().format(timeFormatter), id, estado, (i + 1), maxRequisicoesPorLed);

                        enviarPatchBasyx(url, "\"" + estado + "\"");

                        // Aguarda até o MQTT responder (ou estourar tempo limite de 10 segundos)
                        int timeout = 0;
                        while(temposEnvio.containsKey(id) && timeout < 200) {
                            Thread.sleep(50);
                            timeout++;
                        }

                        Thread.sleep(500);
                    }
                    estado = !estado;
                } catch (Exception e) {}
            }

            System.out.println("\n\n[SISTEMA] Bateria de testes concluída (30 requisições por LED). Encerrando rotina...");
            System.exit(0); // Força a saída e invoca o ShutdownHook para gravar o JSON

        }).start();
    }

    private static void imprimirStatusGeral() {
        StringBuilder sb = new StringBuilder("\rMensagens processadas pelo BaSyx -> ");
        for (String id : LEDS) {
            sb.append(id).append(": ").append(contadoresIndividuais.get(id).get()).append(" | ");
        }
        System.out.print(sb.toString());
    }

    private static void enviarPatchBasyx(String url, String value) throws Exception {
        URL u = new URL(url);
        String host = u.getHost();
        int port = u.getPort() == -1 ? 80 : u.getPort();
        String path = u.getFile();
        byte[] body = value.getBytes(StandardCharsets.UTF_8);
        String cabecalho = "PATCH " + path + " HTTP/1.1\r\n"
                + "Host: " + host + ":" + port + "\r\n"
                + "Content-Type: application/json\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n\r\n";
        try (Socket sock = new Socket(host, port)) {
            OutputStream os = sock.getOutputStream();
            os.write(cabecalho.getBytes(StandardCharsets.US_ASCII));
            os.write(body);
            os.flush();
            InputStream is = sock.getInputStream();
            byte[] buf = new byte[1024];
            while (is.read(buf) != -1) {
            }
        }
    }
}
