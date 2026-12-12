# Pesquisa Técnica (Fase 0): Inteligência de Ações Americanas (`004-stocks-inteligencia`)

**Feature**: `004-stocks-inteligencia` (`com.cryptostocks.stocks`)  
**Data**: 2026-11-26  
**Referência Base**: `Constitution v1.0.0` (Princípios I–VI, Portões G1–G8) e Blueprint Técnico Compartilhado (versões estáveis 2026)

---

## 1. Mapeamento de Fontes 100% Gratuitas e Orçamento de Cotas para as 13 Subvisões

### Decision
Operar integralmente as **13 subvisões** do módulo `stocks` (universo contínuo **Top 200 ações americanas** + busca sob demanda de qualquer ticker válido no `Detalhe da Ação`) sobre um consórcio de **6 provedores públicos/gratuitos** com cadência escalonada em 4 camadas, sem qualquer assinatura paga:

1. **Yahoo Finance Public (`query1.finance.yahoo.com` com sessão `cookie+crumb` em cache)**: cotações em lote (`v7/finance/quote`) para Top 200 + ~30 ETFs + índices macro (`^BVSP`, `^GSPC`, `^IXIC`), além de séries históricas diárias de 5 anos (`v8/finance/chart`), protegido por failover automático para Finnhub Free + SEC EDGAR + FRED + *stale-while-revalidate* diante de `403`/`429` (ver Seção 6).
2. **SEC EDGAR APIs Oficiais (`data.sec.gov` e `www.sec.gov`, cabeçalho `User-Agent` obrigatório, cap conservador de `5 req/s`)**: fonte autoritativa e imune a bloqueios anti-bot de varejo para demonstrativos fundamentalistas XBRL (`companyfacts`), balanços `10-Q`/`10-K`, fatos relevantes (`8-K` Atom/JSON), transações de executivos (`Form 4` XML), carteiras institucionais trimestrais (`Form 13F-HR` XML) e composição de ETFs (`Form N-PORT`).
3. **Finnhub Free Tier (`finnhub.io/api/v1`, `60 req/min`)**: métricas complementares (`stock/metric`), calendário e surpresas de balanços (`calendar/earnings`), notícias corporativas específicas por ticker (`/company-news`), failover priorizado de cotações (`/quote`), IPOs (`/calendar/ipo`) e backup de transações de insiders (`stock/insider-transactions`).
4. **Nasdaq Public Calendar APIs (`api.nasdaq.com/api/calendar/*` e `/api/ipo/calendar`, cap educado `1 req/2s` com cache)**: agenda econômica dos EUA (`economicevents`), agenda de dividendos (`dividends`), agenda complementar de balanços (`earnings`) e IPOs EUA (`ipo/calendar`), com failover automático para FRED + Finnhub + SEC EDGAR em caso de `403`/`429`.
5. **FRED API (`api.stlouisfed.org/fred`, `120 req/min` gratuito)**: validação oficial e failover de séries macroeconômicas e índices dos EUA (`SP500`, `NASDAQCOM`, `CPIAUCSL`, `PAYEMS`, `UNRATE`, `FEDFUNDS`, `GDP`, `PCEPI` e `/fred/releases/dates`) para o `Calendário Econômico (EUA)` e faixa macro de `Overview`.
6. **Câmbio Compartilhado via `shared` (`FxRatePort`)**: `USD/BRL` consumido exclusivamente via `FxRatePort` do kernel `shared` (AwesomeAPI Economia / Frankfurter ECB, zero duplicação).

> **Fronteira de Notícias (`004` vs. `007` — Zero Coleta RSS Duplicada)**: `st_stock_news` (`004`) possui propriedade exclusiva sobre **notícias corporativas e específicas por ticker de ações americanas** ingeridas via **Finnhub `/company-news`** e **SEC EDGAR `8-K`** (fatos relevantes oficiais com parser XML anti-XXE). O módulo `004` **NUNCA** faz polling dos feeds RSS/Atom macro/cripto nem de `Finnhub /news?category=general,crypto`, que são de propriedade exclusiva de `007-social-noticias-plataforma` (`pl_news_item`).

#### Matriz de Fontes, Cadência e Orçamento de Cotas por Subvisão

| # | Subvisão | Camada de Cadência | Fonte Primária Gratuita | Fallback Gratuito | Consumo Estimado vs. Limite |
|---|---|---|---|---|---|
| 1 | `Overview` (Macro, Destaques, Setores, 7 Resumos) | **15 min** (pregão) | Yahoo batch (`^BVSP`, `^GSPC`, `^IXIC`, Top 200) + `shared` `FxRatePort` (`USD/BRL`) + agregação local SQL | Finnhub `/quote` (rotação priorizada `<= 60 req/min`) + FRED (`SP500`/`NASDAQCOM`) + PostgreSQL/Caffeine *stale-while-revalidate* | `5 req/ciclo × 26 ciclos/pregão = 130 req/dia` (~`20 req/h`, **1,0%** de ~2.000 req/h do Yahoo) |
| 2 | `Mercado` (Tabela Top 200) | **15 min** (preço/RSI/dist.) + **Diária** (fundam.) | Yahoo `v7` batch (compartilhado com `Overview`) + SEC EDGAR `companyfacts` + Ta4j `DecimalNum` (RSI-14 local) | Finnhub `/quote` + `stock/metric` + SEC EDGAR `10-Q`/`10-K` + *stale-while-revalidate* | **0 req adicional** em 15m (reuso total do batch); `200 req/noite` SEC EDGAR em 40s (**50%** do teto de 5 req/s) |
| 3 | `Detalhe da Ação` (Top 200 + Sob Demanda) | **15 min** (Top 200) / **Sob demanda** (outros tickers) | Persistência local `st_*` (Top 200); Yahoo `v8` + Finnhub `/quote` + `/stock/metric` + SEC `companyfacts` (sob demanda) | Finnhub `/quote` + SEC EDGAR XBRL + Cache Caffeine 15 min + fallback determinístico nos blocos qualitativos | Cold lookup protegido por **Bucket4j (`3 req/min`, `15 req/h` por IP)**; `<= 4 req` externas por ticker inédito |
| 4 | `Comparar` (1 a 3 ações) | Reuso integral de `Detalhe` + `st_stock_ohlcv_daily` | Leitura 100% local para Top 200; cold lookup rate-limited para ticker fora do Top 200 | Dados parciais marcados como `—`/`N/A` + *stale-while-revalidate* | **0 req externa** para Top 200 |
| 5 | `Balanço` (`Hoje`, `7d`, `30d`, `Todos`) | **Diária** (agenda) + **15 min** (divulgações de `Hoje` em BMO/AMC) | Finnhub `/calendar/earnings` + Nasdaq `calendar/earnings` | SEC EDGAR `8-K` (Item 2.02) / `10-Q`/`10-K` + último snapshot válido (`stale: true`) | Agenda: `2 req/dia`; Delta `Hoje`: `<= 15 req/ciclo` Finnhub em dias de pico (**< 25%** de 60 req/min) |
| 6 | `Notícias` (Feed Corporativo EUA — `st_stock_news`) | **15–30 min** | **Exclusivamente** Finnhub `/company-news` (Top movimentadas / universo monitorado) + **SEC EDGAR `8-K`** (fatos relevantes oficiais) — **zero** RSS macro/cripto (`007`) | Cache local + deduplicação por `canonical_url_hash` (`stale: true` se indisponível) | `~12 req/ciclo` Finnhub (**20%** de 60 req/min) + SEC EDGAR `8-K` condicional (`ETag`/`If-Modified-Since`) |
| 7 | `Insiders` | **Diária** (noturna) | SEC EDGAR `submissions` + `Form 4` XML (Top 200) | Finnhub `stock/insider-transactions` | `~250 req/noite` a `5 req/s` (~50s no SEC EDGAR) |
| 8 | `Fundos (13F)` | **Trimestral** (verificação diária de novos filings 13F-HR) | SEC EDGAR `Form 13F-HR` (`informationTable.xml`) para ~20 gestores institucionais de referência | Preservação do último trimestre reportado | `~40 req/trimestre` (**< 0,1%** do limite SEC) |
| 9 | `ETFs` | **15 min** (cotação) + **Diária/Periódica** (constituintes) | Yahoo batch (~30 ETFs no mesmo lote de 15m) + SEC EDGAR `Form N-PORT` | Finnhub `/quote` (rotação priorizada) + metadados SEC em cache local | **0 req adicional** em 15m; `~30 req/semana` SEC EDGAR |
| 10 | `Dividendos` | **Diária** (noturna) | Nasdaq `calendar/dividends` + eventos de dividendos do Yahoo `v8/finance/chart?events=div` | SEC EDGAR `companyfacts`/`8-K` (`DividendsCommonStockCash`) + última distribuição válida (`stale: true`) | `~20 req/dia` Nasdaq (espaçadas `1 req/2s`) |
| 11 | `Calendário Econômico (EUA)` (+ `IPOs EUA`) | **Diária** (agenda) + **15 min** (eventos do dia em janela de divulgação) | Nasdaq `calendar/economicevents` + `/api/ipo/calendar` + FRED API (`CPI`, `NFP`, `UNRATE`, `FEDFUNDS`, `GDP`) | FRED API (`/fred/releases/dates` + séries oficiais) + Finnhub `/calendar/ipo` + SEC `S-1` + *stale-while-revalidate* | `<= 4 req/ciclo` em horários de divulgação (**< 4%** do limite FRED `120 req/min`) |
| 12 | `Aceleração` (0–100) | **15 min** (recalculo determinístico local) + **Diária** (enriquecimento IA) | Cálculo 100% local sobre `st_stock_quote_snapshot` + `st_stock_ohlcv_daily` + `st_earnings_event` | Narrativa determinística estruturada PT-BR | **0 req externa** de mercado; `<= 15` chamadas IA em cache por pregão |
| 13 | `Relatórios` (`Pré-Mercado` e `Fechamento`) | **2× por dia útil de pregão EUA** (5 dias/semana) | Consolidação local de `st_*` + `AiAnalysisPort` (`Gemini Free` / `Ollama Local`) | Gerador determinístico estruturado PT-BR | **0 req externa** de mercado; **2 chamadas IA/dia útil** (`~44/mês`) |

### Rationale
- Rejeita completamente provedores com cotas inviáveis para Top 200 e garante sustentabilidade de longo prazo com folga operacional superior a 70% em todos os limites públicos.
- O desacoplamento entre coleta (batch assíncrono em PostgreSQL/TimescaleDB) e leitura HTTP (via Caffeine + PostgreSQL) assegura tempo de resposta `< 200 ms` p95 nas telas e protege o sistema contra picos de navegação.
- `stocks` atua como proprietário único dos dados de ações dos EUA para toda a plataforma: `001 Portfolio`, `005 Bubble` e `006 Análise Técnica` consomem os dados já persistidos por `stocks` via API pública do Spring Modulith (`StocksQuotePort` e `UsStocksMarketDataPort`), eliminando 100% de chamadas duplicadas (Princípio IV).

### Alternatives Considered
- **Alpha Vantage (Free Tier — 25 req/dia)**: Descartado; incapaz de cobrir sequer uma única varredura diária de 200 ações.
- **Financial Modeling Prep / FMP (Free Tier — 250 req/dia)**: Descartado como fonte primária; insuficiente para cotações em 15 min + fundamentalistas + balanços + ETFs + dividendos.
- **Polygon.io / Massive Free (5 req/min, somente EOD sem fundamentais/13F)**: Descartado; não entrega intraday 15m, insiders, 13F nem calendário econômico.
- **Stooq CSV**: Descartado como primário devido ao limite diário não documentado que retorna HTTP `200` com corpo HTML de erro.

---

## 2. Calendário de Pregão NYSE/Nasdaq, Fuso Horário (`America/New_York` vs. `America/Sao_Paulo`) e Publicação dos `Relatórios`

### Decision
Implementar o serviço puro de domínio `UsMarketCalendar` apoiado pela tabela `st_us_market_holiday` (criada na migração consolidada `V042__stocks_macro_sectors_and_holidays.sql` com carga inicial dos feriados oficiais da NYSE/Nasdaq 2026–2027 e sessões de fechamento antecipado às `13:00 ET`), operando exclusivamente sobre `Clock` UTC injetável e conversões explícitas entre `ZoneId.of("America/New_York")` e `ZoneId.of("America/Sao_Paulo")` (BRT).

- **Fonte Única da Verdade (*Single Source of Truth* — `004` vs. `005`/`006`)**: `st_us_market_holiday` (`004`) é a única tabela de feriados NYSE/Nasdaq em todo o monólito; `005 bubble` (que restringe `bb_market_calendar_holiday` exclusivamente à B3) e `006 technicalanalysis` consomem feriados e status de sessão americana **exclusivamente** via `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`.

- **Regra de Dia Útil de Pregão EUA**: `DayOfWeek` de segunda a sexta **E** ausente de `st_us_market_holiday` com `closure_type = 'FULL_CLOSE'` (cobrindo *New Year's Day*, *MLK Day*, *Presidents' Day*, *Good Friday*, *Memorial Day*, *Juneteenth*, *Independence Day*, *Labor Day*, *Thanksgiving* e *Christmas*, inclusive datas de observância na sexta ou segunda).
- **Agendamento das 2 Edições Diárias (`FR-031` e `FR-032`)**:
  - **`PRE_MARKET`**: agendado às **`07:50` `America/Sao_Paulo` (BRT)** somente em dias úteis de pregão EUA (sempre anterior à abertura de Nova York — seja `10:30 BRT` no horário de verão dos EUA ou `11:30 BRT` no inverno dos EUA).
  - **`MARKET_CLOSE`**: agendado para **`16:15` `America/New_York`** em dias regulares (15 minutos após o fechamento de `16:00 ET`, consolidando leilão de fechamento) ou **`13:15` `America/New_York`** em dias de *early close* (`13:00 ET`, ex.: véspera de *Independence Day*, pós-*Thanksgiving* e véspera de Natal) — convertendo-se automaticamente para `17:15`/`18:15 BRT` (ou `14:15`/`15:15 BRT`) sem depender do fuso padrão da JVM.
- **Guarda de Fins de Semana e Feriados (`SC-009`)**:
  - O scheduler consulta `UsMarketCalendar.isTradingDay(todayNy)` antes de qualquer geração; se `false`, encerra imediatamente sem persistir registro (garantindo **zero** edições vazias ou fictícias).
  - O endpoint `GET /api/v1/stocks/reports` sempre inclui `marketCalendarContext` com `isTradingDayToday`, `latestPublishedTradingDate`, `nextExpectedPublicationAtUtc` e `nonTradingDayNoticePtBr` (exibido claramente quando acessado em sábado, domingo ou feriado).
- **Cadência de Cotações 15m Fora do Pregão**:
  - Durante o pregão regular (`09:30`–`16:15 ET` em dias úteis), o job roda a cada 15 min (`status = OPEN`).
  - Fora do pregão (`PRE_MARKET`, `AFTER_HOURS`, `CLOSED`), preserva as últimas cotações válidas com `market_status` e `quote_as_of` explícitos, evitando telas zeradas (`Edge Case` de consulta fora do horário regular).

### Rationale
- Elimina bugs clássicos de mudança de horário de verão (DST) dos Estados Unidos (março/novembro) em relação ao Brasil (sem horário de verão desde 2019).
- Garante determinismo total nos testes unitários e de integração usando `Clock.fixed(...)`.

### Alternatives Considered
- **Cron fixo em BRT para Fechamento (`17:15` BRT fixo o ano todo)**: Rejeitado; durante o inverno dos EUA (novembro–março), o mercado fecha às `18:00 BRT`, fazendo um cron fixo às `17:15 BRT` publicar o relatório de fechamento 45 minutos antes do pregão terminar.
- **Depender de API externa de feriados a cada execução**: Rejeitado; cria ponto único de falha. A tabela local `st_us_market_holiday` versionada via Flyway garante funcionamento 100% offline e determinístico.

---

## 3. Modelo Determinístico de `Aceleração` (0–100) e Síntese PT-BR via Spring AI `2.0.2` com Fallback Determinístico

### Decision
Separar estritamente **cálculo quantitativo** (100% determinístico em Java puro com `BigDecimal` no domínio) de **redação narrativa em PT-BR** (enriquecida via `AiAnalysisPort` do `shared` com fallback determinístico automático e validação anti-consultiva):

#### 3.1 Fórmula Determinística da Pontuação `Aceleração` (`0–100`)
Calculada sobre os indicadores reais persistidos das Top 200 ações (usando `BigDecimal`, `MathContext(20, RoundingMode.HALF_EVEN)`, resultado final arredondado em `int` `[0, 100]`):

1. **Momento de Preço (0–30 pontos)**: retorno 12 meses (`change_12m_pct`) + retorno 20 pregões + posição relativa acima da SMA 20 e SMA 50 (calculadas localmente sobre `st_stock_ohlcv_daily`).
2. **Zona Técnica de RSI-14 (0–20 pontos)**: RSI-14 computado via Ta4j `0.29.0` (`DecimalNum`) — pontuação máxima na faixa construtiva `52–68`, pontuação intermediária em `45–52` e `68–75`, penalização moderada em sobrecompra extrema `> 80` ou fraqueza `< 40`.
3. **Proximidade da Máxima de 52 Semanas (0–20 pontos)**: distância `"Da Máxima"` (`0%` a `-5%` = `20 pts`; `-5%` a `-15%` = `14 pts`; `-15%` a `-25%` = `8 pts`; `< -25%` = `0–4 pts`).
4. **Volume Relativo Direcional (0–15 pontos)**: razão `daily_volume / avg_volume_30d` — **somente pontua acima de 5 pts quando `daily_change_pct >= 0`** (evitando premiar dias de distribuição/queda com alto volume!).
5. **Catalisador Fundamentalista e de Balanço (0–15 pontos)**: surpresa positiva no último trimestre divulgado (`eps_surprise_pct > 0`), reação de preço positiva pós-balanço (`price_reaction_pct > 0`) e `ROE > 0` quando aplicável.

#### 3.2 Classificação Determinística dos Selos de Estágio por Cor (`FR-030`)
- **`EARLY_GREEN` (Verde — *Estágio Inicial*)**: `score` entre `55` e `74`, `RSI-14 < 65` e distância da máxima entre `-8%` e `-25%`.
- **`HEATED_YELLOW` (Amarelo — *Aquecido / Estendido*)**: `score >= 65` com `RSI-14 >= 70` **OU** distância acima da SMA 20 `> +12%`.
- **`BREAKOUT_ADVANCED` (Krypton Ice Cyan / Ciano — *Rompimento / Aceleração Avançada*)**: `score >= 75`, `RSI-14 < 70`, distância da máxima `>= -5%` e volume relativo `>= 1,25×` em dia positivo.
*(Ações abaixo de `55` pontos não entram na vitrine de destaques de `Aceleração`, mantendo foco em sinais relevantes.)*

#### 3.3 Pipeline de Síntese PT-BR (IA Gratuita/Local + Guardrail + Fallback Determinístico)
Aplicado de forma uniforme em: (a) 3 blocos qualitativos do `Detalhe da Ação` (`Informações a Favor`, `Pontos de Atenção`, `Informações de Risco`), (b) explicação escrita de `Aceleração`, e (c) `Relatórios` diários (`Pré-Mercado` e `Fechamento`):

1. **Montagem de Contexto Factual Imutável**: o serviço de aplicação serializa exclusivamente os números apurados (`BigDecimal` formatados em `PT-BR`, datas e títulos reais de notícias) em um objeto `FactualSnapshotPrompt`.
2. **Chamada via `AiAnalysisPort` (`shared`, Spring AI `2.0.2` `ChatClient`)**:
   - Provedor configurável: `Gemini 2.5 Flash` (cota gratuita Google AI Studio) ou `Ollama` local (`gemma3:12b`/`gemma3:4b`) para privacidade total e cota ilimitada.
   - *System Prompt* proíbe terminantemente recomendações de compra/venda, verbos imperativos financeiros e criação de qualquer número não presente no payload factual, exigindo saída JSON estruturada.
   - Execução **fora de qualquer `@Transactional`** (Princípio V), protegida por `Resilience4j` (`TimeLimiter 20s`, `CircuitBreaker`).
3. **Validador Pós-IA (`NarrativeGuardrailValidator` no domínio)**:
   - Valida schema JSON, ausência de expressões prescritivas proibidas (regex para `"compre"`, `"venda"`, `"recomendamos comprar"`, `"hora de entrar"`, `"alvo de preço garantido"`, etc.) e presença obrigatória do aviso não-consultivo (`FR-033`).
4. **Fallback Automático Determinístico Estruturado**:
   - Diante de erro de rede, HTTP `429`/cota esgotada, timeout, provedor IA desabilitado ou rejeição pelo `NarrativeGuardrailValidator`, o módulo invoca imediatamente os geradores determinísticos em Java puro (`DeterministicQualitativeGenerator`, `DeterministicAccelerationNarrator`, `DeterministicReportGenerator`), montando frases analíticas claras em PT-BR ancoradas 100% nos valores reais (ex.: *"Negocia a US$ 138,45, a -3,20% da máxima de 52 semanas, com RSI-14 em 62,40 e surpresa positiva de +8,50% no último balanço."*), persistindo `generation_source = 'DETERMINISTIC_FALLBACK'` e anexando o aviso informacional padrão.
5. **Cache Persistente por Data/Fingerprint**:
   - Contextos qualitativos do `Detalhe da Ação` são cacheados em `st_qualitative_context` com chave `(ticker, snapshot_date, data_fingerprint)` por 24h (regerando apenas se houver novo pregão/balanço), preservando a cota gratuita.

### Rationale
- Garante **zero alucinação numérica** na pontuação `0–100` e **100% de aderência** ao Princípio VI (postura estritamente informacional) e `SC-008`/`SC-009`.
- Mesmo com `GEMINI_API_KEY` ausente e sem Ollama rodando, 100% das 13 subvisões funcionam imediatamente com textos estruturados legíveis em PT-BR.

### Alternatives Considered
- **Pedir ao LLM para calcular o score `0–100` diretamente**: Rejeitado; scores não-reprodutíveis violam auditabilidade financeira e podem divergir dos números da tabela.
- **Usar apenas templates fixos sem opção de IA**: Rejeitado; contraria a Clarificação 3 da especificação que solicita síntese por IA gratuita/local com fallback determinístico.

---

## 4. Cálculo da Reação Real de Preço Pós-Balanço (Preservando Reações Inversas)

### Decision
Implementar `PostEarningsReactionCalculator` no domínio puro (`BigDecimal`, `RoundingMode.HALF_EVEN`) distinguindo explicitamente a sessão de divulgação (`release_session`):

- **`BMO` (*Before Market Open* no dia `D`)**:
  - `pre_release_close_usd` = fechamento oficial do último pregão anterior (`D-1`) em `st_stock_ohlcv_daily`.
  - `post_release_price_usd` = fechamento oficial do dia `D` após o término do pregão (`CLOSE_TO_CLOSE`), ou última cotação intradiária do ciclo de 15 min enquanto o pregão `D` estiver aberto (`INTRADAY_LATEST`).
- **`AMC` (*After Market Close* no dia `D`)**:
  - `pre_release_close_usd` = fechamento oficial do dia `D`.
  - `post_release_price_usd` = fechamento oficial do próximo dia útil de pregão `D+1` (`CLOSE_TO_CLOSE`), ou última cotação intradiária de `D+1` (`INTRADAY_LATEST`). Antes da abertura de `D+1`, caso haja cotação estendida confiável ou enquanto aguarda abertura regular, o estado permanece `PENDING` até a primeira leitura regular válida de `D+1`.
- **Fórmula**: `price_reaction_pct = ((post_release_price_usd - pre_release_close_usd) / pre_release_close_usd) * 100`.
- **Invariante de Reação Inversa (`FR-015`, `SC-004`)**: `eps_surprise_pct` e `price_reaction_pct` são calculados, persistidos e exibidos em colunas independentes, sem qualquer derivação automática de sinal entre si (uma empresa com `eps_surprise_pct = +12,40%` e `price_reaction_pct = -6,85%` exibe fielmente ambos os sinais opostos).

### Rationale
- Espelha a prática institucional de mercado dos EUA (onde resultados `AMC` só se refletem no fechamento regular seguinte) e evita o erro comum de atribuir a variação do dia `D` a um balanço divulgado somente após às 16:00 ET.

### Alternatives Considered
- **Usar sempre a variação diária da data do calendário**: Rejeitado; distorce 100% dos balanços divulgados no pós-mercado (`AMC`, maioria das big techs como NVDA, AAPL, MSFT).

---

## 5. Guardrails Analíticos, Tratamento de `N/A`/`—` e Limite de 3 Ações em `Comparar`

### Decision
Codificar os guardrails especificados nos Edge Cases e requisitos funcionais diretamente no domínio, contratos REST e componentes React:

1. **Small Caps / Baixa Liquidez em `Maiores Altas` (`FR-003`)**: classificar `liquidity_tier` no domínio (`MEGA >= $200B`, `LARGE >= $10B`, `MID >= $2B`, `SMALL < $2B`; sinalizador `low_liquidity_warning = true` quando `market_cap_usd < $2B` ou `avg_dollar_volume_30d < $10M`), exibindo sempre `marketCapUsd` e liquidez tanto no cartão de `Overview` quanto na tela expandida.
2. **Amostra Setorial Explícita (`FR-005`, `FR-006`)**: toda agregação em `st_sector_performance` armazena e expõe `monitored_stock_count` (contagem real de ações monitoradas naquele setor) + flag `small_sample_warning = (monitored_stock_count < 8)` para alertar visualmente quando poucos papéis compõem a média setorial.
3. **Direção de Preço em `Maior Volume` (`FR-003`)**: o DTO de destaque de volume exige `dailyChangePct`, `priceDirection` (`UP`, `DOWN`, `FLAT`) e `dailyVolume`, renderizando sinal `+`/`-` + ícone textual de direção junto à cor (Princípio V — acessibilidade sem depender apenas de cor).
4. **Defasagem Trimestral em `Fundos 13F` (`FR-027`, `SC-007`)**: `quarter_end_date`, `filing_date` e `lag_disclosure_notice` são campos `NOT NULL` no banco e obrigatórios no OpenAPI tanto na listagem (`GET /api/v1/stocks/funds`) quanto no detalhamento (`GET /api/v1/stocks/funds/{id}/holdings`).
5. **Métricas Não Aplicáveis (`P/L`, `ROE`, Dividendos, IPO < 5 anos) (`FR-011`, `SC-010`)**:
   - `pe_ratio` é gravado como `NULL` sempre que `eps_ttm <= 0` (prejuízo líquido).
   - `roe_pct` é gravado como `NULL` sempre que `shareholders_equity <= 0` (patrimônio líquido negativo).
   - Todas as consultas `ORDER BY` de colunas numéricas na tabela `Mercado` aplicam explicitamente `NULLS LAST` tanto em `ASC` quanto em `DESC`, garantindo ordenação estável. No frontend, `null` renderiza `—` com tooltip explicativo `"Não aplicável / indisponível"`.
   - Em `Detalhe da Ação`, o bloco `Panorama de 5 Anos` calcula `history_span_days` e `has_full_five_years`; quando `< 1.800` dias corridos, exibe selo informativo *"Histórico disponível desde MM/AAAA (IPO recente)"*.
6. **Comparação Lado a Lado (`Comparar`, `FR-018`, `FR-019`, `SC-005`)**:
   - Limite estrito de **1 a 3 tickers distintos** validado em três camadas: (a) UI bloqueando adição do 4º item ou duplicata sem perder os selecionados; (b) Controller REST validando lista e deduplicação; (c) Value Object `ComparisonSet` no domínio rejeitando `> 3` ou duplicatas com RFC 9457 `422 Unprocessable Entity` (`COMPARE_LIMIT_EXCEEDED` / `DUPLICATE_TICKER_IN_COMPARE`).
   - O gráfico comparativo usa **TradingView Lightweight Charts `5.3.0`** com `chart.addSeries(LineSeries, ...)` (API v5 obrigatória) e normalização percentual acumulada (`0,00%` no primeiro pregão comum da janela selecionada) para comparar ações de faixas nominais distintas (ex.: `$20` vs. `$900`).

### Rationale
- Evita interpretações enganosas recorrentes em plataformas de mercado de varejo e assegura integridade visual e matemática mesmo diante de dados incompletos ou atípicos.

### Alternatives Considered
- **Substituir `P/L` negativo por `0` ou `-1`**: Rejeitado; distorce filtros (`P/L < 15`) e coloca empresas com prejuízo no topo de ordenações crescentes de ações "baratas".

---

## 6. Resiliência, Cadeia de Failover Yahoo/Nasdaq (`403`/`429`), Degradação Graciosa Isolada por Subvisão, Cache e Segurança OWASP ASVS L2

### Decision
- **Cadeia Automatizada e Testável de Failover para Yahoo Finance (`cookie+crumb`) e `api.nasdaq.com` em `403`/`429`**:
  - Endpoints públicos não-oficiais (`Yahoo Finance cookie+crumb` e `api.nasdaq.com`) podem responder intermitentemente com HTTP `403 Forbidden` (WAF/invalidated crumb) ou `429 Too Many Requests`. Para eliminar falhas em cascata e garantir **zero HTTP `500`** na API do módulo `stocks`:
    1. **Detecção & Disparo Limpo do Circuit Breaker (Resilience4j `2.4.0`)**:
       - Cada adaptador (`YahooFinanceBatchAdapter`, `NasdaqCalendarAdapter`, `SecEdgarAdapter`, `FinnhubStocksAdapter`, `FredMacroAdapter`) opera sob instâncias dedicadas de `CircuitBreaker`, `TimeLimiter`, `RateLimiter` e `Retry` (backoff exponencial + jitter respeitando `Retry-After`; **zero retry cego** em `403`, com apenas 1 tentativa controlada de renovação de `cookie+crumb` no Yahoo antes de contabilizar falha).
       - Ao receber `403`/`429` recorrentes (`minimumNumberOfCalls=4`, `failureRateThreshold=50%`, `waitDurationInOpenState=60s..120s`, `permittedNumberOfCallsInHalfOpenState=2`), o `CircuitBreaker` abre (`CLOSED → OPEN`) de forma determinística e desvia imediatamente para o failover sem bloquear *virtual threads*.
    2. **Failover Automático por Provedor Gratuito Estável**:
       - **Quando Yahoo Finance (`cookie+crumb`) retorna `403`/`429`**:
         - **Cotações & Métricas (`Overview`, `Mercado`, `ETFs`, `Detalhe`)**: failover automático para **Finnhub Free** (`/quote`, `/stock/metric`, teto `60 req/min` controlado por `RateLimiter` com rotação priorizada: Tier 1 = tickers em carteira/mais consultados e Top 50 mega-caps; Tier 2 = demais Top 200 em lotes escalonados entre ciclos, mantendo uso real `< 80%` da cota).
         - **Fundamentalistas & Corporativo**: **SEC EDGAR** (`data.sec.gov` XBRL `companyfacts`, `8-K`, `10-Q`, `10-K`, `Form 4`, `13F-HR`, `N-PORT` a `<= 5 req/s`) continua 100% operacional e imune a bloqueios Yahoo/Nasdaq.
         - **Índices Macro EUA**: **FRED API** (`120 req/min`, séries oficiais `SP500`, `NASDAQCOM`) + `shared` `FxRatePort` (`USD/BRL`).
       - **Quando `api.nasdaq.com` retorna `403`/`429`**:
         - **`Balanço`**: **Finnhub Free** (`/calendar/earnings`) + **SEC EDGAR `8-K` (Item 2.02)** / `10-Q` / `10-K`.
         - **`Calendário Econômico (EUA)`**: **FRED API** (`120 req/min`, `/fred/releases/dates` + séries oficiais `CPIAUCSL`, `PAYEMS`, `UNRATE`, `FEDFUNDS`, `GDP`, `PCEPI`).
         - **`Dividendos`**: **SEC EDGAR** (`companyfacts` / `8-K` de declaração de dividendos) + eventos de dividendos previamente persistidos.
         - **`IPOs EUA`**: **Finnhub Free** (`/calendar/ipo`) + **SEC EDGAR** (`S-1`/`424B4`).
    3. **Camada Final — PostgreSQL/Caffeine *Stale-While-Revalidate* Isolado por Subvisão**:
       - Qualquer ativo ou subvisão não renovável dentro da cota de failover é servido diretamente da última leitura válida persistida no PostgreSQL (`st_*`) e cache L1 Caffeine, sinalizando `st_subview_freshness` com `status = STALE | DEGRADED`, `stale: true`, `lastValidAsOfUtc` preservado por subvisão, `activeProvider` atualizado (ex.: `FINNHUB_FALLBACK`, `FRED_FALLBACK`, `STALE_CACHE`) e `userNoticePtBr` amigável (sem stack trace).
       - Subvisões independentes alimentadas por SEC EDGAR (`Insiders`, `Fundos 13F`) ou cálculo local (`Aceleração`, `Relatórios` com fallback determinístico) permanecem `FRESH` (`stale: false`) sem impacto.
- **Isolamento de Falhas por Subvisão (`FR-035`, `SC-010`)**:
  - Cada uma das 13 subvisões (e os blocos `SHORT_INTEREST`/`IPOS`) possui registro dedicado em `st_subview_freshness` (`status = FRESH | STALE | DEGRADED`, `stale: boolean`, `last_valid_as_of_utc`, `active_provider`, `user_notice_pt_br`). Em caso de falha na coleta de `Notícias` ou `Calendário Econômico`, apenas o registro da subvisão afetada muda para `STALE`/`DEGRADED`, preservando integralmente os dados válidos anteriores sem afetar nenhuma das demais 12 subvisões.
- **Cache L1 Caffeine (`3.3.1`) via Spring Cache (Redis-ready)**:
  - Namespaces dedicados no `CacheManager`: `stocks:overview` (TTL 2 min, max 8 entradas), `stocks:market` (TTL 2 min, max 200), `stocks:ticker-detail` (TTL 5 min, max 500), `stocks:on-demand-quote` (TTL 15 min, max 500), `stocks:funds` / `stocks:etfs` / `stocks:dividends` (TTL 60 min), `stocks:reports` (TTL 15 min). Todos os payloads são DTOs `record` serializáveis prontos para promoção a Redis via perfil `redis`.
- **Hardening OWASP ASVS L2 (`G4`)**:
  - **SSRF**: todas as chamadas HTTP saem pelo `SafeHttpClientPort` (`shared`) usando Spring `RestClient`, protocolo `https` exclusivo, allowlist estrita de domínios (`data.sec.gov`, `www.sec.gov`, `query1.finance.yahoo.com`, `query2.finance.yahoo.com`, `fc.yahoo.com`, `finnhub.io`, `api.stlouisfed.org`, `fred.stlouisfed.org`, `api.nasdaq.com`), validação anti-DNS-rebinding (bloqueando loopback, RFC1918, link-local/metadata), `Redirect.NEVER` e timeouts `5s`/`10s`.
  - **XXE**: parsers XML de SEC EDGAR (`Form 4`, `13F-HR`, `N-PORT`, `8-K` Atom) configuram obrigatoriamente `disallow-doctype-decl=true`, `external-general-entities=false` e `external-parameter-entities=false`.
  - **SQL Injection**: 100% de consultas parametrizadas + parâmetro único padronizado `sort=<campo>,<asc|desc>` validado estritamente via enum allowlist (`MarketSortField` / `DividendSortField` / `InsiderSortField`) para `ORDER BY`.
  - **Rate Limiting (Bucket4j `8.22.0`)**: leituras padrão `120 req/min`; endpoints que podem disparar lookup externo sob demanda (`GET /api/v1/stocks/tickers/{ticker}` cold miss, `GET /api/v1/stocks/tickers/search?includeOnDemand=true`) sujeitos ao tier restritivo `3 req/min` e `15 req/h` por IP, retornando HTTP `429` + RFC 9457 `ProblemDetail` + `Retry-After`.
  - **XSS & Sanitização**: `TextSanitizerPort` (OWASP Java HTML Sanitizer `20261110.1`) aplicado a títulos/resumos de notícias corporativas, nomes de executivos/fundos e entradas de busca; URLs externas validadas para `https://` apenas; frontend proíbe `dangerouslySetInnerHTML`.

### Rationale
- Protege a aplicação mesmo em acesso aberto na Fase 1 contra abuso de cota gratuita (DDoS de buscas sob demanda), ataques via feeds externos (XXE/XSS) e vazamento de detalhes internos em falhas de provedores.

### Alternatives Considered
- **Fazer proxy direto do frontend para Yahoo/Finnhub/SEC**: Rejeitado; exporia chaves gratuitas (`VITE_*`), violaria CORS/User-Agent do SEC EDGAR, multiplicaria chamadas por usuário e impediria cache compartilhado e degradação graciosa.
