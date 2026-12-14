#include <WiFi.h>
#include <PubSubClient.h>
#include <DHT.h>
#include <ArduinoJson.h>
#include "time.h"
#include "secrets.h"

const char* ssid = SECRET_WIFI_SSID;
const char* password = SECRET_WIFI_PASS;
const char* mqtt_server = SECRET_MQTT_SERVER;
const int mqtt_port = 1883;

const char* ntpServer = "pool.ntp.org";
const long  gmtOffset_sec = 0;
const int   daylightOffset_sec = 0;

const char* TOPICO_SAIDA = "esp32/telemetria";
const char* topic_commands  = "sensor/led/cmd";
const char* topic_ack = "esp32/led/ack";

WiFiClient espClient;
PubSubClient client(espClient);

#define DHTPIN1 19
#define DHTPIN2 18
#define DHTTYPE DHT22

DHT dht1(DHTPIN1, DHTTYPE);
DHT dht2(DHTPIN2, DHTTYPE);

#define PIN_LED_1 17
#define PIN_LED_2 16
#define PIN_LED_3 4

unsigned long lastMsg = 0;
const long interval = 3000; 

unsigned long long getTime() {
  struct timeval tv;
  if (gettimeofday(&tv, NULL) != 0) {
    return 0;
  }
  return (unsigned long long)(tv.tv_sec) * 1000 + (unsigned long long)(tv.tv_usec) / 1000;
}

void setup_wifi() {
  delay(10);
  WiFi.begin(ssid, password);
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
  }
  configTime(gmtOffset_sec, daylightOffset_sec, ntpServer);
}

void callback(char* topic, byte* payload, unsigned int length) {
  char jsonBuffer[length + 1];

  for (int i = 0; i < length; i++) {
    jsonBuffer[i] = (char)payload[i];
  }
  jsonBuffer[length] = '\0';

  StaticJsonDocument<200> doc;
  DeserializationError error = deserializeJson(doc, jsonBuffer);

  if (error) {
    return;
  }

  bool ledAlterado = false;
  String ledAtuado = "";

  if (doc.containsKey("LedRed1")) {
    digitalWrite(PIN_LED_1, doc["LedRed1"] ? HIGH : LOW);
    ledAlterado = true;
    ledAtuado = "LedRed1";
  }
  else if (doc.containsKey("LedRed2")) {
    digitalWrite(PIN_LED_2, doc["LedRed2"] ? HIGH : LOW);
    ledAlterado = true;
    ledAtuado = "LedRed2";
  }
  else if (doc.containsKey("LedRed3")) {
    digitalWrite(PIN_LED_3, doc["LedRed3"] ? HIGH : LOW);
    ledAlterado = true;
    ledAtuado = "LedRed3";
  }

  if (ledAlterado) {
      StaticJsonDocument<200> ackDoc;
      ackDoc["led"] = ledAtuado;
      ackDoc["status"] = "ACK_OK";
      // Adiciona o timestamp de 13 dígitos para o Java comparar
      ackDoc["time"] = getTime(); 

      char ackString[200];
      serializeJson(ackDoc, ackString);

      client.publish(topic_ack, ackString);
      
      // Reset da flag para não enviar ACKs duplicados
      ledAlterado = false; 
    }
}

void reconnect() {
  while (!client.connected()) {
    if (client.connect("ESP32_Client_TCC")) {
      client.subscribe(topic_commands);
    } else {
      delay(5000);
    }
  }
}

void setup() {
  Serial.begin(115200);
  pinMode(PIN_LED_1, OUTPUT);
  pinMode(PIN_LED_2, OUTPUT);
  pinMode(PIN_LED_3, OUTPUT);
  
  dht1.begin();
  dht2.begin();

  setup_wifi();
  client.setServer(mqtt_server, mqtt_port);
  client.setCallback(callback);
}

void loop() {
  if (!client.connected()) reconnect();
  client.loop();

  unsigned long now = millis();
  if (now - lastMsg > interval) {
    lastMsg = now;

    float t1 = dht1.readTemperature();
    float h1 = dht1.readHumidity();
    float t2 = dht2.readTemperature();
    float h2 = dht2.readHumidity();

    StaticJsonDocument<300> doc;
    doc["temp1"] = isnan(t1) ? 0 : t1;
    doc["hum1"]  = isnan(h1) ? 0 : h1;
    doc["temp2"] = isnan(t2) ? 0 : t2;
    doc["hum2"]  = isnan(h2) ? 0 : h2;
    doc["rssi"]  = WiFi.RSSI();
    doc["uptime"]= millis() / 1000;
    doc["freeHeap"]= ESP.getFreeHeap();
    doc["time"]  = getTime();

    char jsonString[300];
    serializeJson(doc, jsonString);

    client.publish(TOPICO_SAIDA, jsonString);
  }
}