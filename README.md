# Middleware para Digital Twins: Avaliação Prática do Eclipse BaSyx

Pacote de replicação do Trabalho de Conclusão de Curso que avalia, de forma
prática e sistemática, o middleware de código aberto Eclipse BaSyx na
implementação de Digital Twins aderentes ao padrão Asset Administration Shell
(AAS). O repositório reúne o firmware do ativo físico, o ambiente de execução
em contêineres, os medidores de métricas e os artefatos usados nos
experimentos descritos no TCC.

## Estrutura do repositório

| Pasta | Conteúdo |
|-------|----------|
| `CodigosArduino/` | Firmware do ESP32 (`main.ino`) que lê os sensores DHT22, publica telemetria via MQTT e recebe comandos. |
| `DockerImage/env/` | Ambiente completo em `docker-compose`: AAS Environment, AAS/Submodel Registry, Web UI, Mosquitto (MQTT), DataBridge, InfluxDB e Telegraf. |
| `CodigosAuxiliares/` | Projeto Java (Maven) com os medidores de latência e de recursos usados na coleta das métricas GQM. |
| `JMeter/` | Plano de teste (`JMeterTCC.jmx`) para a avaliação de desempenho do AAS Environment. |
| `JSONAAS/` | Modelo do AAS do ativo (`AAS.json`). |

## Pré-requisitos

- [Docker](https://www.docker.com/) e Docker Compose
- [Arduino IDE](https://www.arduino.cc/en/software) com suporte a ESP32 e as
  bibliotecas `WiFi`, `PubSubClient`, `DHT` e `ArduinoJson`
- [Java 17+](https://adoptium.net/) e [Maven](https://maven.apache.org/) para os medidores
- [Apache JMeter](https://jmeter.apache.org/) para o teste de carga
- Hardware: ESP32, dois sensores DHT22 e três atuadores (LEDs/relés)

## Configuração dos segredos

Os valores sensíveis (credenciais de WiFi e token/senha do InfluxDB) não são
versionados. Antes de executar, crie as suas cópias a partir dos exemplos:

**Firmware (ESP32):**

```
cp CodigosArduino/main/secrets.h.example CodigosArduino/main/secrets.h
```

Preencha em `secrets.h` a rede WiFi, a senha e o IP do broker MQTT.

**Ambiente Docker:**

```
cp DockerImage/env/.env.example DockerImage/env/.env
```

Defina em `.env` a senha (`INFLUXDB_PASSWORD`) e o token (`INFLUX_TOKEN`) do
InfluxDB. O mesmo token é usado pelo InfluxDB, pelo Telegraf e pela Web UI.

## Como executar

1. **Subir o ambiente:**

   ```
   cd DockerImage/env
   docker compose up -d
   ```

   Serviços expostos: AAS Environment em `http://localhost:8081`, Web UI em
   `http://localhost:3000`, InfluxDB em `http://localhost:8086` e broker MQTT
   na porta `1883`.

2. **Gravar o firmware:** abrir `CodigosArduino/main/main.ino` na Arduino IDE
   (com o `secrets.h` já preenchido) e enviar para o ESP32.

3. **Coletar as métricas (Q2 e Q4):** no projeto `CodigosAuxiliares`, compilar
   e executar a classe `org.uff.br.Main`. A coleta roda até ser interrompida
   com `Ctrl + C`, quando o arquivo de métricas é gerado.

   ```
   cd CodigosAuxiliares
   mvn compile
   ```

4. **Desempenho do AAS Environment (Q3):** abrir `JMeter/JMeterTCC.jmx` no
   Apache JMeter e executar o plano de teste.

## Observações

- O `AAS.json` é o modelo do ativo carregado pelo AAS Environment.
- As métricas, as equações e a metodologia GQM estão descritas no TCC.
