package org.uff.br;

public class Main {

    public static void main(String[] args) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n\n[ENCERRANDO] Sinal de parada detectado.");
            LogMetricas.salvar();
        }));

        System.out.println("==================================================");
        System.out.println("  COLETOR GQM - EXECUÇÃO AUTOMÁTICA E SIMULTÂNEA  ");
        System.out.println("==================================================");
        System.out.println("Iniciando todos os módulos de coleta...");

        try {
            // Q2.1 - Latência de Entrada (Físico -> Digital)
            System.out.println("-> [Q2.1] Ativando monitoramento de telemetria...");
            Q2_1_SincronizacaoEntrada.iniciar();

//            // Q2.2 - Latência de Saída (Digital -> Físico)
//            System.out.println("-> [Q2.2] Ativando controle intercalado de LEDs...");
//            Q2_2_SincronizacaoSaida.iniciar();
//
//            // Q3 - Desempenho da API (Throughput e Tempo de Resposta)
//            System.out.println("-> [Q3] Ativando teste de carga contínuo...");
//            Q3_DesempenhoAPI.iniciar();
//
//            // Q4 - Recursos Computacionais (CPU e RAM dos Contêineres)
//            System.out.println("-> [Q4] Ativando estatísticas globais do Docker...");
//            Q4_RecursosComputacionais.iniciar();

            System.out.println("\n[SUCESSO] Todos os módulos estão rodando.");
            System.out.println("Pressione 'Ctrl + C' para interromper a coleta e gerar o arquivo 'metricas_tcc.json'.");

            travarExecucao();
        } catch (Exception e) {
            System.err.println("\n[ERRO FATAL] Falha ao iniciar um dos módulos: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void travarExecucao() {
        while (true) {
            try {
                Thread.sleep(60000);
            } catch (InterruptedException e) {
                break;
            }
        }
    }
}
