# Pesquisa Técnica e Decisões Arquiteturais (Fase 0): Radar Monitor e Alertas Personalizados

**Feature**: `003-monitor-alertas` | **Módulo Spring Modulith**: `com.cryptostocks.monitor` | **Data**: `2026-11-26`  
**Referências Canônicas**: [spec.md](./spec.md) · [constitution.md](../../.specify/memory/constitution.md) · Blueprint Compartilhado 2026 (Stack & Alocações Zero-Colisão)

> Todas as decisões abaixo consolidam as diretrizes do blueprint técnico 2026 da plataforma, resolvem integralmente os requisitos funcionais (`FR-001`–`FR-019`) e as 3 clarificações da Sessão `2026-11-26` da especificação `003-monitor-alertas`, sem deixar qualquer pendência técnica em aberto.

---

## 1. Avaliação Orientada a Eventos no Ciclo de 5 Minutos (Zero Chamadas Externas Duplicadas)

- **Decision**: O módulo `com.cryptostocks.monitor` NÃO possui clientes HTTP externos (`adapter/out/marketdata` inexistente) nem agendadores de coleta própria. A avaliação de alertas é disparada exclusivamente por um `@ApplicationModuleListener` (`RadarCycleCompletedEventListener`) que consome o evento transacional `RadarCycleCompletedEvent(cycleId, asOf, assetsProcessed, assetsDegraded, stale, freshnessStatus, updatedSymbols)` publicado pelo módulo `002-radar-cripto` (`com.cryptostocks.radar.api`) via **Spring Modulith 2.1.2 Event Publication Registry** (padrão *Transactional Outbox* persistido em `event_publication`). Ao receber o evento, o caso de uso `EvaluateMonitorCycleUseCase` lê em lote os snapshots já calculados dos **Top 250 criptoativos** através de `RadarSnapshotQueryPort.findAllCurrentSnapshots()` (`List<RadarAssetSnapshotView>` em `com.cryptostocks.radar.api`, utilizando `event.asOf()`) e aplica idempotência por `cycleId` via tabela `mn_evaluation_cycle_checkpoint`.
- **Rationale**:
  - Atende integralmente à **Clarificação 1** da `spec.md` (`FR-004`, `SC-001`) e ao **Princípio IV (Gate G5)** da Constituição: **0 chamadas HTTP redundantes** às APIs gratuitas (Binance Public Data, CoinGecko Demo), mantendo o orçamento consolidado da plataforma em ~2,1% da cota da Binance e 79,2% (`7.920/10.000 req/mês`, `< 80%`) do CoinGecko Demo (`72,0%` do `002 radar` + `7,2%` do `007 platform`, com `0` chamadas adicionais do `003 monitor`).
  - O *Transactional Outbox* do Spring Modulith garante entrega *at-least-once* mesmo em caso de reinicialização da JVM durante um ciclo; o checkpoint por `cycle_id` + chave única `(triggered_at, filter_id, asset_symbol, cycle_id)` na hipertabela `mn_alert_event` torna o processamento **efetivamente único (*effectively-once*)**, evitando duplicidade de disparos no feed `Real Time`.
  - Diante de limite temporário de cota externa no `radar` (`stale = true` no `RadarCycleCompletedEvent`), o Monitor preserva a última leitura válida de `Business` e `Real Time`, propagando `stale: true` e `asOf` UTC no feed sem apagar estados ativos legítimos (*stale-while-revalidate*).
- **Alternatives Considered**:
  - *Polling agendado independente (`@Scheduled`) no Monitor consultando a Binance/CoinGecko*: Rejeitado — violaria diretamente o Princípio IV (chamadas externas duplicadas sobre o mesmo universo Top 250) e multiplicaria o risco de HTTP 429.
  - *Consulta SQL direta / `JOIN` nas tabelas `rd_asset_snapshots` do módulo `radar`*: Rejeitado — violaria o Princípio I (Gate G1) de isolamento estrito entre módulos Spring Modulith e impediria futura extração independente.
  - *Avaliação síncrona dentro da transação de coleta do `radar`*: Rejeitado — acoplaria a latência de avaliação de alertas customizados ao ciclo de ingestão do `radar` e poderia causar rollback do snapshot de mercado em caso de erro no `monitor`.

---

## 2. Motor Determinístico de Regras em Java Puro (`BigDecimal`) e Detector Estático de Contradições (Lógica E / AND)

- **Decision**: Implementar no pacote puro `com.cryptostocks.monitor.domain` (zero imports de Spring, JPA ou Jackson) dois serviços de domínio determinísticos:
  1. **`AlertRuleEvaluator`**: avalia listas de `RuleCondition` (`sealed interface` tipada para os 8 indicadores de `FR-012`) em lógica estritamente **E (AND)** contra uma projeção imutável `AssetSnapshotView` contendo exclusivamente `BigDecimal` (com `MathContext(20, RoundingMode.HALF_EVEN)` e `compareTo`) e enums fechados. A ausência de histórico em qualquer indicador exigido (`null` / `—`) retorna o resultado tipado `EvaluationOutcome.InsufficientData` (tratado como não-correspondente, nunca falso positivo e sem `NullPointerException`).
  2. **`RuleContradictionDetector`**: executa verificação formal de satisfatibilidade por **interseção de domínios** antes de qualquer persistência:
     - Agrupa todas as condições de um alerta pela chave canônica `(indicator, timeframe, parameterOuHorizon)`.
     - **Domínios numéricos (`RSI`, `STOCHASTIC`, `MARKET_CAP`, `PRICE_MOVEMENT`)**: converte tanto faixas categóricas (`RSI OVERSOLD -> (-∞, 30)`, `NEUTRAL -> [30, 70]`, `OVERBOUGHT -> (70, +∞)`; `STOCHASTIC OVERSOLD -> (-∞, 20)`, `NEUTRAL -> [20, 80]`, `OVERBOUGHT -> (80, +∞)`) quanto comparadores (`>`, `>=`, `<`, `<=`, `=`) em intervalos `BigDecimalInterval(lower, lowerInclusive, upper, upperInclusive)` e calcula a interseção sucessiva. Se o intervalo resultante for vazio (ex.: `RSI 4h > 70` E `RSI 4h < 30`; `RSI 4h = SOBRECOMPRADO` E `RSI 4h <= 50`; `Capitalização > US$ 1B` E `< US$ 500M`; `RSI 4h > 50` E `RSI 4h < 50`), bloqueia o salvamento retornando `422 Unprocessable Entity` (`ProblemDetail` código `LOGICAL_CONTRADICTION`) apontando exatamente os índices e descrições das condições conflitantes.
     - **Domínios categóricos (`TREND`, `TREND_TRANSITION`, `MOVING_AVERAGE_CROSS`, `ATTENTION_VOLUME`)**: converte cada condição no conjunto finito de estados aceitos (`EnumSet`) e calcula a interseção. Se a interseção for vazia (ex.: `Tendência Diário Curto Prazo = Alta Forte` E `Tendência Diário Curto Prazo = Baixa Forte`; `EMA 12 x 50 4h = Acima` E `Abaixo`; `Volume de Atenção = Positivo` E `Negativo`), bloqueia com `422 LOGICAL_CONTRADICTION`.
     - **Validação estrutural dinâmica por indicador (`FR-013`)**: garante que `MARKET_CAP` rejeite qualquer `timeframe` informado, `ATTENTION_VOLUME` e `STOCHASTIC` aceitem exclusivamente `1d`, `MOVING_AVERAGE_CROSS` restrinja `EMA_12_X_EMA_50` a `{1h, 4h, 1d}` e `EMA_9_X_*`/`SMA_9_X_*` a `1d` (em estrito alinhamento 1-para-1 com os campos calculados em `RadarAssetSnapshotView` de `002`), `RSI`/`STOCHASTIC` respeitem `[0, 100]`, `MARKET_CAP` respeite `>= 0` e cada alerta possua de `1` a `10` condições completas válidas — garantindo que nenhuma regra customizada salva caia permanentemente em `InsufficientData`.
- **Rationale**:
  - Elimina 100% do risco de `double`/`float` (Princípio II / Gate G2) e mantém a lógica 100% unitariamente testável sem subir Spring Context (Princípio I & V).
  - Garante `SC-004` (100% de bloqueio de regras vazias, incompletas ou logicamente contraditórias em lógica E) tanto para combinações numéricas quanto mistas (estado categórico + limiar numérico).
  - O limite de `10` condições por alerta e `50` alertas customizados por titular protege o ciclo de 5 minutos contra abuso de CPU/memória (OWASP ASVS / DoS aplicacional).
- **Alternatives Considered**:
  - *Expressões dinâmicas (SpEL, MVEL, Drools, Nashorn/GraalJS)*: Rejeitado — introduz superfície crítica de *Remote Code Execution / Expression Injection* (OWASP Top 10 A03), viola o Princípio III e impede análise estática confiável de contradições.
  - *Avaliação diretamente em SQL dinâmico traduzindo JSONB em cláusulas `WHERE`*: Rejeitado — aumenta risco de SQLi, fragmenta regras entre Java e PostgreSQL e dificulta reavaliação determinística de transição `Business` ↔ `Real Time`.

---

## 3. Semântica de Transição `Real Time` vs. Reconciliação de Estado Ativo `Business` e Reavaliação Imediata

- **Decision**: Separar estritamente os dois modelos de projeção em tabelas dedicadas com reconciliação determinística via `AlertTransitionReconciler`:
  - **`mn_active_alert_state` (`Business`)**: tabela relacional enxuta armazenando **exclusivamente** pares `(filter_id, asset_symbol)` atualmente verdadeiros. A cada ciclo de 5 minutos:
    - `INATIVO → ATIVO`: insere registro em `mn_active_alert_state` (`activated_at = evaluatedAt`) **e** emite um evento imutável em `mn_alert_event` (`Real Time`).
    - `ATIVO → ATIVO`: atualiza `last_verified_at`, `current_price_usd`, `market_cap_rank` e `matched_metrics_json` em `mn_active_alert_state`, **sem** duplicar evento no feed `Real Time` enquanto o estado apenas perdura.
    - `ATIVO → INATIVO` (ou `InsufficientData` / saída do Top 250): **remove automaticamente** a linha de `mn_active_alert_state` (`FR-003`), **preservando intacto** o histórico cronológico já gravado em `mn_alert_event` (`Real Time`).
  - **`mn_alert_event` (`Real Time`)**: hipertabela **TimescaleDB 2.31.2** particionada por `triggered_at TIMESTAMPTZ` (`chunk_time_interval = 7 dias`), com política nativa de compressão após `7 dias` e retenção automática de `30 dias` (superando amplamente o mínimo de `24 horas` exigido nas Assumptions da `spec.md`).
  - **Reavaliação imediata em criação/edição de alerta customizado (`FR-014`)**: ao criar (`POST`) ou editar (`PUT`) um alerta customizado, o serviço `ManageCustomAlertService` consulta o último snapshot Top 250 em memória/DB via `RadarSnapshotQueryPort.findAllCurrentSnapshots()` (0 chamadas externas, `< 15 ms`), reconcilia imediatamente `mn_active_alert_state` apenas para aquele alerta e grava eventos de transição recém-disparados, garantindo feedback imediato ao usuário sem aguardar o próximo ciclo de 5 minutos.
  - **Combinação multi-filtro no feed (`FR-008`)**: selecionar múltiplos filtros (misturando `Pré-definidos` e `Customizados`) aplica **união (`OR`)** entre os filtros habilitados (`WHERE filter_id = ANY(:selectedFilterIds)`), preservando linhas distintas quando um mesmo ativo aciona múltiplos filtros simultaneamente, cada linha identificada por ícone, cor e nome do filtro acionado.
- **Rationale**:
  - Separa perfeitamente a consulta cronológica de alto volume (`Real Time`, indexada por `(filter_id, triggered_at DESC)` em hipertabela) do estado corrente mutável (`Business`, com remoção automática limpa e cardinalidade reduzida).
  - Evita poluição de eventos repetidos a cada 5 minutos para ativos que permanecem em sobrevenda por várias horas, mantendo o feed `Real Time` focado em disparos reais recém-ocorridos.
  - Garante zero chaves estrangeiras da hipertabela `mn_alert_event` para tabelas mutáveis (requisito operacional para compressão TimescaleDB sem travas de `ON DELETE CASCADE`) e zero FKs cruzando fronteiras de módulo (`sh_assets` / `rd_*`).
- **Alternatives Considered**:
  - *Calcular `Business` dinamicamente em tempo de leitura a cada requisição `GET /api/v1/monitor/feed`*: Rejeitado — não preservaria `activated_at` exato da entrada no estado ativo, dificultaria paginação/ordenação consistente sob múltiplos filtros e recomputaria 250 ativos × N filtros em toda consulta.
  - *Tabela única unificando eventos `Real Time` e estado `Business` com flag `is_active`*: Rejeitado — incompatível com compressão eficiente de chunks antigos no TimescaleDB (exigiria `UPDATE` em chunks antigos para desativar estados de longa duração).

---

## 4. Catálogo Curado de 13 Presets por Perfil Operacional e Preservação de Stablecoins (*Risk-Off*)

- **Decision**:
  - **Catálogo de Presets (`mn_preset_filter`)**: populado deterministicamente via migração Flyway versionada (`V031__monitor_seed_presets.sql`) com acesso estritamente `SELECT` para o papel de runtime `app_user` (nunca alterável ou sobrescritível por alertas customizados do usuário, garantindo separação absoluta entre abas `Pré-definidos` e `Customizados`, mesmo em caso de nomes idênticos — `Edge Case #5`). Cobre integralmente os **13 presets** especificados em `FR-007`:
    - **Day Trade (`1h`)**: `Golden Cross 1h`, `Death Cross 1h`, `Mudança de Tendência Alta 1h`, `Mudança de Tendência Baixa 1h`, `Queda de 1h`.
    - **Swing Trade (`4h`)**: `Hora de Acompanhar` (`EMA 12 > EMA 50` 4h + `RSI 4h > 70`), `Alta Explosiva` (`EMA 12 > EMA 50` 4h + transição `Alta → Alta Forte`), `Possível Oportunidade de Reentrada` (Tendência Diária `Alta`/`Alta Forte` + `RSI 4h < 30`), `Bullish Supremo` (confluência altista `4h` + `Diário`), `Movimento Bullish` (Tendência 4h altista + Volume de Atenção positivo + `RSI 4h >= 50`), `Ascensão de Preço 4h` (`variação 4h >= +5%` + Tendência 4h altista).
    - **Position Trade (`Diário`/`Semanal`)**: `Possível Fundo` (`Média RSI Diária <= 32` E `Capitalização de Mercado > US$ 1.000.000.000`) e `Possível Fundo Semanal` (`Média RSI Semanal <= 35` E `Capitalização de Mercado > US$ 1.000.000.000`).
  - **Preservação explícita de Stablecoins (`FR-015`, `SC-006`)**: `AlertRuleEvaluator` **nunca** exclui ativos com `isStablecoin == true` (`USDT`, `USDC`, `PYUSD`, `DAI`, `FDUSD`, etc.) em nenhum preset nem alerta customizado. Cada registro em `mn_alert_event` e `mn_active_alert_state` carrega `is_stablecoin BOOLEAN`, permitindo ao frontend exibir um marcador contextual discreto (`Stablecoin · Sinal Risk-Off`) sem suprimir o alerta e sem emitir recomendação de compra/venda.
  - **Rótulos estritamente informativos (`FR-017`, Gate G8)**: todas as descrições, dicas contextuais, pontos de atenção de risco e metadados da API seguem postura estritamente informativa, proibindo verbos imperativos de investimento (`compre`, `venda`, `entre agora`, `garantido`).
- **Rationale**: Garante rastreabilidade 1-a-1 com `FR-007`, `FR-015`, `FR-017` e imutabilidade dos presets curados sob a mesma disciplina de versionamento Flyway.
- **Alternatives Considered**:
  - *Armazenar presets em código Java hardcoded sem tabela*: Rejeitado — impediria indexação unificada por UUID, cache uniforme de detalhes por `filterId` e integridade referencial em `mn_active_alert_state.preset_filter_id`.
  - *Filtrar stablecoins por padrão com opção de "mostrar stablecoins"*: Rejeitado — violaria frontalmente `FR-015` e `SC-006`, que exigem visibilidade normal sem supressão.

---

## 5. Isolamento de Falhas nos Detalhes do Filtro (`Tentar novamente`) e Cache L1 Caffeine

- **Decision**: Segregar a consulta de **detalhes/dica contextual** de um filtro em um endpoint REST dedicado e isolado (`GET /api/v1/monitor/filters/{filterId}/details`), separado tanto da listagem de filtros (`GET /api/v1/monitor/filters/presets`, `GET /api/v1/monitor/filters/custom`) quanto da consulta do feed (`GET /api/v1/monitor/feed`).
  - No backend, a resposta de detalhes de presets é servida via **Spring Cache + Caffeine 3.3.1** (cache `monitor:preset-details`, TTL `30m`, pronto para perfil `redis`), evitando pressão desnecessária no banco.
  - No frontend (**React 19.3.1 + TanStack Query 5.108.4**), cada popover/drawer de detalhes usa uma query independente (`queryKey: ['monitor', 'filter-details', filterId]`, `retry: 0` automático para resposta imediata de erro + botão explícito **Tentar novamente** invocando `refetch()`). Uma falha `500`/`503`/timeout nesse endpoint exibe um aviso amigável isolado **exclusivamente** dentro do card de detalhes daquele filtro (ex.: `Bullish Supremo`), sem desmarcar o filtro na seleção ativa, sem travar a navegação e sem impactar o feed ou outros filtros selecionados.
- **Rationale**: Satisfaz com precisão cirúrgica `FR-009`, `US2 AS4` e `SC-005` com arquitetura naturalmente desacoplada (*bulkhead* de UI e API).
- **Alternatives Considered**:
  - *Embutir todas as descrições longas e critérios detalhados dentro de `GET /api/v1/monitor/filters/presets`*: Rejeitado — impediria demonstrar e isolar a recuperação graciosa sob demanda de detalhes de um filtro específico e inflaria o payload inicial do seletor.

---

## 6. Idempotência de Salvamento, Titularidade (`owner_id` + RLS) e Hardening OWASP ASVS L2

- **Decision**:
  - **Idempotência contra duplicação em falhas temporárias (`FR-018`, `SC-007`)**:
    - `POST /api/v1/monitor/filters/custom` e `PUT /api/v1/monitor/filters/custom/{alertId}` exigem cabeçalho `Idempotency-Key` (UUID v4). O frontend gera uma chave única ao abrir/submeter o formulário e **reutiliza exatamente a mesma chave** em qualquer nova tentativa após falha de rede/5xx, preservando 100% dos campos preenchidos no estado local do formulário.
    - O backend persiste `mn_idempotency_record` (`PK (owner_id, idempotency_key)`, `request_hash SHA-256`, `response_status`, `response_body_json`, `expires_at = NOW() + INTERVAL '24 hours'`) na **mesma transação JDBC** da criação/atualização de `mn_custom_alert`. Retentativas com mesma chave e mesmo hash devolvem a resposta original sem criar alerta duplicado; mesma chave com payload diferente retorna `409 Conflict` (`ProblemDetail`).
    - Controle de concorrência otimista (`@Version` em `mn_custom_alert` e `mn_monitor_preference`) previne sobrescrita silenciosa em abas simultâneas.
  - **Titularidade e RLS pronta para Fase 2 (`Clarificação 2`, Gate G3)**:
    - Todas as tabelas pessoais (`mn_custom_alert`, `mn_monitor_preference`, `mn_idempotency_record`) possuem `owner_id UUID NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` com `ENABLE/FORCE ROW LEVEL SECURITY` aplicado ao papel não-superusuário `app_user` via `RlsJpaTransactionManager` (`SET LOCAL app.current_owner_id`, alimentado por `OwnerContextPort.currentOwner()` com Java 25 `ScopedValue`).
    - Tabelas mistas (`mn_alert_event`, `mn_active_alert_state`) aplicam política RLS escopada: `SELECT` permite `filter_origin = 'PRESET' OR owner_id = current_owner_id`; mutações pelo runtime HTTP só permitem linhas `CUSTOM` do próprio `owner_id`. O avaliador de ciclo em background itera em escopo controlado (Fase 1: `OwnerId` padrão da instância; Fase 2: per-owner via `OwnerContextPort.runAs(OwnerId, Supplier<T>)`), mantendo isolamento multi-tenant sem enfraquecer `app_user`.
  - **Sanitização OWASP & Anti-Injection (Gate G4)**:
    - `name` (`3..80` chars) e `description` (`0..500` chars) passam obrigatoriamente por `TextSanitizerPort` (**OWASP Java HTML Sanitizer `20261110.1`** em política estrita de texto puro `HtmlPolicyBuilder().toFactory()` + remoção de caracteres de controle ASCII + normalização Unicode NFC) antes da validação de tamanho/persistência.
    - `icon` e `color` são restritos a enums fechados de tokens de design (`AlertIcon`, `AlertColor`), bloqueando injeção de CSS/SVG/URLs.
    - Ordenação dinâmica no feed usa `SortWhitelistResolver` com allowlist explícita (`triggeredAt`, `activatedAt`, `marketCapRank`, `assetSymbol`).
    - Todos os endpoints protegidos por **Spring Security 7** (headers CSP estrito, `nosniff`, `DENY`, `Permissions-Policy`), **Bucket4j 8.22.0** (Read `120/min`, Write `30/min`) e **RFC 9457 `ProblemDetail`** (zero stack traces).
- **Rationale**: Cumpre integralmente os Princípios III (NON-NEGOTIABLE) e V, garantindo prontidão sem migração destrutiva para login/OAuth2/JWT na Fase 2 e proteção real contra XSS, SQLi, Mass Assignment, IDOR e duplicação em retentativas.
- **Alternatives Considered**:
  - *Persistir alertas customizados em `localStorage` do navegador*: Rejeitado na **Clarificação 2** da `spec.md` — perderia alertas entre dispositivos/limpeza de cache e impediria validação/sanitização autoritativa e avaliação contínua no servidor.
  - *Deduplicação baseada apenas em `UNIQUE (owner_id, name)`*: Rejeitado — impediria o usuário de renomear livremente e não resolveria corretamente retentativas com payload idêntico devolvendo `201`/`200` transparente (além de exigir erro `409` em vez de sucesso idempotente).

---

## 7. Sinalização Discreta de Novos Eventos, Alerta Sonoro em 1 Clique (Web Audio API) e Gráfico Rápido Compartilhado (`USD`)

- **Decision**:
  - **Atualização automática e destaque discreto (`Clarificação 3`, `FR-004`)**:
    - O hook `useMonitorFeed` (TanStack Query `5.108.4`) sincroniza com o ciclo de 5 minutos usando polling leve a cada `30s` (condicionado à visibilidade da aba via `refetchIntervalInBackground: false` e suportando `ETag`/hash de `lastCycleAt` para respostas `304 Not Modified` sem carga de banco) + recarregamento imediato ao alternar modo/filtros ou salvar alertas.
    - Um relógio local leve no frontend atualiza a cada `15s` exclusivamente a formatação do tempo relativo (`há 1 minuto`, `há 3 minutos`) e exibe o horário exato no fuso de exibição do usuário (`America/Sao_Paulo` / BRT padrão no Brasil) formatado via `Intl.DateTimeFormat` a partir do `Instant` UTC retornado pela API (Princípio II / Gate G2).
    - Novos eventos detectados após o carregamento inicial recebem classe CSS de destaque discreto no topo da lista (realce suave por `4s` + badge `"Novo"`, acompanhado de texto explícito para acessibilidade `aria-live="polite"`).
  - **Alerta sonoro opcional em 1 clique (`Clarificação 3`, `FR-004`)**:
    - Preferência `soundAlertEnabled` persistida em `mn_monitor_preference` com padrão **`false` (desligado)**, alternável em 1 clique na barra do Monitor.
    - Quando ativado pelo usuário (gesto explícito satisfazendo políticas de autoplay dos navegadores), novos disparos no modo `Real Time` acionam um aviso sonoro curto e suave sintetizado via **Web Audio API** (`OscillatorNode` + `GainNode` com envelope suave de ~220ms). Não depende de arquivos `.mp3`/`.wav` externos, não amplia diretivas CSP (`media-src`) e degrada silenciosamente se `AudioContext` estiver bloqueado.
  - **Inspeção rápida de gráfico preservando `USD` (`FR-016`, `SC-006`)**:
    - Cada linha de `Real Time` e `Business` aciona o componente compartilhado `QuickChartModal` (`frontend/src/shared/components/QuickChartModal.tsx`, compartilhado com `002-radar-cripto`, construído sobre **TradingView Lightweight Charts `5.3.0`** utilizando estritamente a API v5 `chart.addSeries(CandlestickSeries, ...)`, `HistogramSeries` para Volume e `LineSeries` para RSI em múltiplos painéis).
    - Os dados do gráfico são servidos pelo endpoint fino `GET /api/v1/monitor/assets/{symbol}/quick-chart`, que delega 100% em processo à porta pública `RadarSnapshotQueryPort.findInlineChartData(symbol, timeframe, currency, limit)` (`Optional<RadarInlineChartView>`, 0 chamadas externas duplicadas!), resolve a moeda de cotação preferencial via `CurrencyPreferencePort` (padrão `USD`, evitando abertura acidental em `BRL`) e retorna aviso explícito não-consultivo. Fechar o modal (botão ou tecla `ESC`) retorna exatamente ao feed preservando modo, filtros selecionados e posição de rolagem.
- **Rationale**: Entrega experiência fluida, acessível, compatível com CSP estrito e 100% aderente às Clarificações 1–3 e ao Princípio V/VI.
- **Alternatives Considered**:
  - *WebSockets / SSE dedicados na Fase 1*: Rejeitado como complexidade prematura — como o ciclo do Radar é determinístico a cada 5 minutos, polling condicional leve com `ETag`/`304` + TanStack Query entrega latência perceptiva imediata após o fechamento do ciclo com infraestrutura 100% stateless e compatível com qualquer proxy HTTP.
  - *Arquivo de áudio hospedado em CDN externa*: Rejeitado — violaria CSP estrito (`default-src 'self'`), adicionaria dependência externa desnecessária e risco de latência/bloqueio.
