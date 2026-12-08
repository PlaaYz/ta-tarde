# Faxina — limpador de downloads e WhatsApp — design

## Intenção

O celular dele (Galaxy A14 5G, Android 15) está ficando sem espaço. O app acha o que ocupa espaço à toa em `Download/` e na mídia do WhatsApp e apaga de vez, depois de uma revisão, para o espaço voltar na hora. É o primeiro de três apps (Faxina, contador de hábitos, monitor de bateria).

## Objetivos

- Abrir e ver em segundos "dá pra liberar até X GB", separado em categorias.
- Achar o mesmo arquivo repetido (o meme encaminhado em 5 grupos) pelo conteúdo, não pelo nome.
- Revisar com miniatura e tamanho, e apagar em lote com uma confirmação.
- Mostrar quanto liberou.

## Fora do escopo

- Pastas fora de `Download/` e do WhatsApp (câmera, `Pictures/`, outros apps).
- Limpar cache de apps, desinstalar apps.
- Qualquer coisa em segundo plano ou agendada. O app só roda aberto.
- Lixeira ou desfazer (decisão dele: o espaço tem que voltar na hora).

## Anti-objetivos

- Apagar foto ou vídeo da câmera.
- Apagar a última cópia de um arquivo duplicado.
- Apagar algo que ele não viu na revisão.
- Mexer em banco de dados ou backup do WhatsApp (`Databases/`, `Backups/`).

## Abordagens consideradas

1. **Acesso a todos os arquivos + varredura própria + apagar de vez com revisão** — escolhida. Enxerga tudo (APK, zip, PDF, áudio, status) e devolve o espaço na hora.
2. MediaStore sem permissão forte + lixeira do sistema — descartada. Não enxerga arquivos que não são mídia de outros apps, e a lixeira segura o espaço por 30 dias.
3. Acesso total + lixeira própria de 7 dias — descartada. O espaço só volta quando a lixeira esvazia.

## Restrições

- Permissão `MANAGE_EXTERNAL_STORAGE`, concedida em `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`. O app é instalado por fora da loja, então não há revisão da Play Store.
- Pastas permitidas (as que existirem):
  - `/storage/emulated/0/Download`
  - `/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media`
  - `/storage/emulated/0/Android/media/com.whatsapp.w4b/WhatsApp Business/Media`
  - `/storage/emulated/0/WhatsApp/Media` (caminho antigo)
- Trava de escopo: todo caminho é canonizado antes de apagar e precisa estar dentro de uma pasta permitida. Links simbólicos são ignorados.
- Arquivos sempre ignorados: `.nomedia` e qualquer coisa sob `Databases/` ou `Backups/`.
- Mesmo repositório e mesma chave de assinatura do Sono. Novo módulo Gradle `:faxina`, pacote `dev.tatarde.faxina`.

## Design

**Varredura** (corrotina em IO, com progresso na tela): percorre as pastas permitidas e monta `FileInfo(path, size, modified, root, kind)`. `kind` sai da extensão: IMAGE, VIDEO, AUDIO, VOICE (pasta `WhatsApp Voice Notes`), DOC, APK, ARCHIVE ou OTHER.

**Duplicados:** agrupa por tamanho (só arquivos ≥ 50 KB), depois por hash dos primeiros e últimos 64 KB, e por fim pelo SHA-256 completo dos que sobrarem empatados. Em cada grupo fica uma cópia: a que não está numa pasta `Sent` e, entre essas, a mais antiga. Todas as outras são candidatas.

**Categorias** (um arquivo pode cair em mais de uma; os totais contam cada arquivo uma vez só):

| Categoria | Regra | Já vem marcada |
|---|---|---|
| Cópias repetidas | cópias extras dos grupos de duplicados | sim |
| Status vistos | dentro de `.Statuses` | sim |
| Instaladores | `.apk`, `.xapk`, `.apks` em Download | sim |
| Vídeos grandes do WhatsApp | VIDEO no WhatsApp ≥ 16 MB | não |
| Enviados por ti | dentro de qualquer pasta `Sent` | não |
| Mídia antiga do WhatsApp | > 90 dias | não |
| Áudios de voz antigos | VOICE > 60 dias | não |
| Compactados | `.zip`, `.rar`, `.7z` em Download | não |
| Downloads antigos | qualquer arquivo em Download > 60 dias | não |

**Telas**
1. **Início:** barra do armazenamento (usado/livre via `StatFs`), "dá pra liberar até X GB" (soma de todas as categorias, sem repetir arquivo), botão "Analisar de novo" e cartões das categorias com tamanho e quantidade, do maior pro menor.
2. **Categoria:** grade de miniaturas (imagem e vídeo) ou lista (o resto), com nome, tamanho e data. Seleção por item, "marcar tudo" e ordenar por tamanho ou data. Em Cópias repetidas, cada grupo mostra a cópia que fica (travada) e as que saem.
3. **Revisão:** "Apagar N arquivos (X MB)?" com as miniaturas do que está marcado em todas as categorias. Um botão confirma.
4. **Resultado:** "Liberou X GB" e o novo espaço livre.
5. **Permissão:** explica por que precisa de acesso a todos os arquivos e quais pastas o app toca. Botão abre a tela do sistema.

**Depois de apagar:** chama `MediaScannerConnection.scanFile` nos caminhos apagados, pra galeria não mostrar fantasma.

**Stack:** Kotlin, Compose (Material 3), Coil 3 com o decodificador de vídeo pras miniaturas. Sem banco: a varredura vive na memória enquanto o app está aberto.

## Decisões deixadas pro builder

- Formato dos testes da varredura (pastas temporárias no JVM).
- Visual, seguindo o tema escuro do Sono.
- Detalhes de desempenho do hash (buffer, paralelismo).
