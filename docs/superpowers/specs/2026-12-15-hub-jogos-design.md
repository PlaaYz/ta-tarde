# Hub de jogos (PoE1, PoE2, Warframe) — design

## Intenção

Ele joga Warframe, PoE1 e PoE2 e hoje abre vários sites para saber o que importa. O app é uma central de jogos que só o cutuca quando algo muda de verdade: preço de currency no PoE e build que explodiu no meta. Entra como mais um módulo do repo (`hub`), no mesmo estilo dos outros apps.

## Objetivos

- Tela inicial com um card por jogo e 2-3 destaques do dia.
- PoE currency: watchlist escolhida por ele (Divine, Chaos, Mirror...), com valor, variação em 24h e gráfico pequeno.
- Alertas de currency: "passou de X" e "mexeu mais de Y% em 24h".
- PoE builds: snapshot do ranking a cada checagem; notifica build que sobe N pontos de % de uso ou entra no top 10, com filtro por classe.
- Jogo e liga configuráveis.

## Fora do escopo

- Login, servidor próprio, iOS.
- Warframe na primeira entrega (fase 2: Baro, fissuras, preço na warframe.market, mesma lógica de watchlist e alerta).

## Anti-objetivos

- Notificação em excesso: cada alerta dispara uma vez por cruzamento, com limite diário.
- Quebrar de forma muda quando a fonte de dados mudar: o app tem que mostrar "fonte indisponível" e o último valor com a hora.

## Restrições

- Fontes não oficiais (poe.ninja para currency e builds; warframestat.us e warframe.market na fase 2). Os formatos podem mudar sem aviso e não foram conferidos ao vivo: a primeira tarefa do plano é confirmar os endpoints reais.
- Sem servidor: checagem periódica com WorkManager (mínimo de 15 min no Android).
- Stack igual aos outros módulos: Kotlin, Compose, Room, WorkManager, Retrofit/OkHttp; UI compartilhada em `common`; entra no CI que já gera o APK.

## Abordagens consideradas

1. **App nativo, sem servidor, checagem com WorkManager** — escolhida. Combina com o repo, custo zero, alerta com o app fechado.
2. Backend próprio que coleta e manda push: alerta mais rápido e histórico longo, mas exige servidor e Firebase. Descartada por ora.
3. Só abrir sites num WebView: sem alerta, não resolve o problema.

## Decisões dele

- Escopo e primeira entrega: PoE (currency + builds) primeiro, Warframe depois. Design aprovado em "bora".

## Chamadas minhas (ele pode corrigir)

- "Build super meta" = subiu N pontos de % de uso em poucos dias OU entrou no top 10 da classe. Ele não respondeu qual das duas; os limites ficam configuráveis.
- Padrões iniciais: checagem a cada 30 min, limite de 5 alertas por dia, liga padrão = a liga de temporada atual do jogo.
- Histórico de preço guardado em Room por 30 dias.

## Deixado para quem constrói

Nome do módulo e pacote (seguir `dev.tatarde.*`), esquema do Room, layout exato dos cards, ícones.
