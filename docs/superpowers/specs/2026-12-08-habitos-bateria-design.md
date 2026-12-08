# Hábitos e Bateria — decisões tomadas sem rodada de perguntas

Ele pediu os dois prontos antes de dormir ("manda ver"), então as escolhas abaixo foram feitas por mim e ficam aqui para ele revisar.

## Hábitos

- Dois tipos: **fazer todo dia** (ele marca cada dia feito) e **largar** (conta sozinho os dias desde a última recaída, e ele só marca quando recair).
- Sequência de "fazer": o dia de hoje fica aberto até meia-noite, então a sequência de ontem não quebra de manhã.
- Sugestões iniciais: dormir antes da meia-noite, sem energético, sem celular na cama, beber 2L de água, exercício, sem refri.
- Mapa das últimas 16 semanas por hábito; toque num dia passado para corrigir. Arquivar guarda o histórico, apagar remove tudo.
- Lembrete diário às 21:00 (configurável), só se falta marcar algum hábito de "fazer".
- Sem integração com o Sono por enquanto (precisaria de um ContentProvider entre os apps).

## Bateria

- Leitura a cada 30 min por WorkManager: nível, se está carregando, tela ligada, e eventos de uso desde a última leitura (`UsageStatsManager.queryEvents`). Sem serviço rodando o tempo todo.
- "Segundo plano" = tempo com foreground service ativo (`FOREGROUND_SERVICE_START/STOP`). É o sinal público mais próximo de "rodando escondido"; wakelocks e o consumo exato por app não são acessíveis a apps comuns.
- Tela Agora: nível atual, gráfico de 24 h (verde = carregando), relatório da noite 0h–7h com os apps ativos com a tela apagada, ritmo de gasto %/h com tela ligada vs apagada (7 dias, sem contar o tempo carregando).
- Tela Apps: ranking de 24 h ou 7 dias com tempo na tela e em segundo plano.
- Permissões: acesso ao uso (`PACKAGE_USAGE_STATS`) e `QUERY_ALL_PACKAGES`, para mostrar nome e ícone de todos os apps. Dados guardados por 14 dias.
