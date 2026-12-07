# Monitor de sono — design

## Intenção

Ele acha que anda dormindo mal e quer entender o porquê. O app registra o sono automaticamente, coleta um check-in rápido de manhã e, depois de algumas semanas, mostra quais hábitos estão ligados às noites ruins. Não pode pesar na bateria durante a noite.

Aparelho alvo: Samsung Galaxy A14 5G (SM-A146M) com One UI 7 / Android 15 (última atualização grande do aparelho). Tem acelerômetro, giroscópio, proximidade e sensor de luz, então a Sleep API tem os dois sinais que usa (movimento e luz).

## Objetivos

- Detectar sozinho a hora que ele dormiu e acordou, sem precisar apertar "começar" toda noite.
- Check-in de manhã em menos de 15 segundos.
- Histórico por noite e um painel de "o que piora teu sono" em linguagem simples.
- Tudo local, sem internet, sem conta. Interface em português.

## Fora do escopo (v1)

- Fases do sono (leve/profundo/REM): sem relógio no pulso, o celular só chuta.
- Gravar ronco ou áudio.
- Despertador inteligente.
- Nuvem, sincronização, exportar pro Health Connect (fica pra v2).
- Diagnóstico médico. O app mostra um aviso fixo sobre sinais de apneia (ronco alto, acordar sem ar, sonolência de dia) que pedem médico.

## Anti-objetivos (falhou mesmo que funcione)

- Gasto de bateria perceptível à noite.
- Qualquer notificação ou vibração entre o horário de dormir e o de acordar.
- Depender de ele lembrar de ligar alguma coisa à noite.
- Números sem explicação ou jargão estatístico.

## Restrições

- **Sleep API** (`ActivityRecognition.getClient().requestSleepSegmentUpdates`, play-services-location 24.0.0). O tutorial oficial está marcado como descontinuado, mas a API continua documentada. minSdk 29, target 35.
- Permissão em tempo de execução `ACTIVITY_RECOGNITION`.
- A inscrição na Sleep API se perde quando o celular reinicia: reinscrever no `BOOT_COMPLETED`, ao atualizar o app e sempre que ele abrir.
- `SleepSegmentEvent` pode chegar com até ~1 dia de atraso. `SleepClassifyEvent` chega a cada ~10 min, com confiança 0–100, movimento 1–6 e luz 1–6.
- A detecção da Sleep API erra às vezes (celular longe da cama, luz acesa). Por isso a correção manual é obrigatória e não um extra.
- A Samsung mata processos em segundo plano. O onboarding pede para colocar o app em "Nunca suspender" (Bateria > Limites de uso em segundo plano) abrindo essa tela direto, e explica o motivo.

## Abordagens consideradas

1. **Sleep API + diário de manhã** — escolhida. Gasto quase zero, porque quem detecta é o Play Services. Não mostra fases e erra às vezes, compensado pela edição manual.
2. Sensores próprios + microfone — descartada. Serviço em primeiro plano a noite inteira (5–10% de bateria), luta contra o sistema de suspensão da Samsung e vai contra a exigência de bateria.
3. Só diário — descartada. Zero bateria, mas depende de memória e chute de horário, e os dados ficam ruins.

## Design

**Stack:** Kotlin, Jetpack Compose (Material 3), Room, WorkManager. Uma activity só. Sem serviço em primeiro plano, sem wakelock, sem leitura de sensor pelo próprio app.

**Coleta**
- `BroadcastReceiver` recebe o `PendingIntent` da Sleep API (`SEGMENT_AND_CLASSIFY_EVENTS`) e grava em Room com `goAsync()`.
- Tabela `classify_events(ts, confidence, motion, light)`, apagada depois de 60 dias.
- Tabela `nights(id, date, sleep_start, sleep_end, source[API|DERIVED|MANUAL], edited)`.
- Montagem da noite: usa o segmento da API quando ele chega. Enquanto não chega, deriva início e fim dos classify events (primeiro e último trecho com confiança ≥ 75 por ≥ 30 min, entre 18h e 14h do dia seguinte). Se depois chegar um segmento da API, ele substitui o derivado, mas nunca sobrescreve uma edição manual.

**Check-in de manhã**
- Notificação diária num horário configurável (padrão 9h) via WorkManager. Também aparece como cartão ao abrir o app se a noite ainda não teve check-in.
- Campos: como acordou (1–5), cafeína depois das 16h, álcool, celular/tela na cama, exercício no dia, cochilo, campo livre. Os sim/não são botões de um toque.
- Tabela `checkins(night_id, rating, caffeine, alcohol, screen, exercise, nap, note)`.

**Telas**
1. **Hoje**: última noite (dormiu às X, acordou às Y, duração), gráfico da noite com a confiança de sono pelos classify events, botão editar horários e cartão de check-in.
2. **Histórico**: lista e barras por noite (duração, horário, nota).
3. **Padrões** (libera com ≥ 7 noites): duração média, regularidade do horário de dormir ("teu horário varia ~1h20 entre os dias"), e para cada hábito a nota média com e sem ele, só quando houver ≥ 3 noites de cada lado ("nos dias com café depois das 16h tu deu nota 2,4; sem café, 3,8").
4. **Ajustes**: horário do check-in, reabrir permissões e "Nunca suspender", apagar dados, aviso médico.

**Onboarding:** pede a permissão de atividade, a de notificação (Android 13+) e a exceção de bateria da Samsung, cada uma com uma frase explicando o porquê.

**Entrega:** um APK que ele instala direto no celular, assinado sempre com a mesma chave para que as atualizações instalem por cima.

## Decisões deixadas pro builder

- Biblioteca de gráfico (ou Canvas em Compose à mão).
- Onde o APK é gerado: compilar nesta máquina se o Android SDK baixar, senão GitHub Actions, com a chave de assinatura guardada fora do repositório.
- Ajuste fino dos limites de confiança da noite derivada depois de algumas noites reais.
