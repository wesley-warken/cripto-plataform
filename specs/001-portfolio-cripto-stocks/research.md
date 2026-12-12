# Pesquisa Técnica (Phase 0): Portfólio de Criptomoedas e Ações Americanas (Stocks)

**Feature**: `001-portfolio-cripto-stocks`  
**Módulo Spring Modulith**: `com.cryptostocks.portfolio`  
**Data**: 2026-11-26  
**Referência Base**: `shared-tech-research.md` (2026-11-26) e `.specify/memory/constitution.md` (v1.0.0)

> Este documento consolida todas as decisões técnicas da Fase 0 específicas do módulo `portfolio`, resolvendo integralmente qualquer incerteza de modelagem contábil, atualização automática em 60 segundos, conversão multimoeda (`USD`/`BRL`/`EUR`), cálculo de rentabilidade histórica, privacidade em duas camadas, exclusão não-destrutiva de carteiras, unificação de favoritos com o `radar` (`002`) e endurecimento de segurança OWASP ASVS Nível 2. **Todas as incertezas técnicas foram integralmente resolvidas.**

---

## 1. Stack Tecnológica Travada (2026) e Alocação Zero-Colisão

- **Decision**: Adotar estritamente a tríade GA harmonizada definida no blueprint da plataforma: **Java 25 LTS** (Virtual Threads + `ScopedValue`), **Spring Boot 4.1.3** (Spring Framework 7, Spring Security 7, Jakarta EE 11, Jackson 3 `tools.jackson.*`), **Spring Modulith 2.1.2**, **PostgreSQL 18 + TimescaleDB 2.31.2**, **Flyway 13.13.0** (`spring-boot-starter-flyway`), **Caffeine 3.3.1** atrás de Spring Cache (pronto para Redis), **Resilience4j 2.4.0**, **Bucket4j 8.22.0**, **OWASP Java HTML Sanitizer 20261110.1** no backend; e **React 19.3.1**, **TypeScript 7.0.2** (`strict: true`), **Vite 8.4.0**, **Tailwind CSS 4.3.5**, **React Router 8.5.3**, **TanStack Query 5.108.4**, **TanStack Table 8.21.3** e **TradingView Lightweight Charts 5.3.0** no frontend.
  - Alocação exclusiva do módulo `001`: pacote `com.cryptostocks.portfolio`, migrações Flyway `V010`–`V019` (`V010`–`V017` alocados, `V018`–`V019` reservados; política pós-faixa por sub-versões `V019_1__...`, `V019_2__...`), **7 tabelas prefixadas `pf_*`**, namespace REST `/api/v1/portfolio/**` e feature frontend `frontend/src/features/portfolio/`.
- **Rationale**: Elimina dívida de EOL das gerações anteriores do Spring Boot (`3.x` e `4.0.x`), garante zero dependências `RC`/`Milestone`, habilita `ScopedValue<UUID>` do Java 25 para propagação segura de `owner_id` em Virtual Threads sem vazamentos de `ThreadLocal`, e configura `StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN` no Jackson 3 para impedir notação científica (`1.25E-6`) em criptoativos fracionários.
- **Alternatives Considered**:
  - *Geração anterior Spring Boot 3.x / Java 21 LTS*: Rejeitados pelo fim de suporte OSS em 2026 e ausência de melhorias JEP 491/Scoped Values (Java 21).
  - *Spring Boot 4.2.0 + Spring AI 2.1.0-RC1*: Rejeitado por conter release candidate na tríade BOM.

---

## 2. Motor Contábil em `BigDecimal`: Dedução de Taxa e Custo Médio Proporcional

- **Decision**: Implementar o cálculo de posição como **serviço de domínio determinístico em Java puro (`PositionCalculator`)** operando sobre a reprodução cronológica (*ledger replay*) imutável dos eventos `pf_contributions` e `pf_withdrawals`, utilizando exclusivamente `java.math.BigDecimal` com `MathContext(20, RoundingMode.HALF_EVEN)` internamente, persistência em `NUMERIC(20,8)` (preços unitários, quantidades e taxas de câmbio) / `NUMERIC(28,8)` (saldos, totais aportados e lucro/prejuízo) e **ZERO `double`/`float`**.
  - **Registro de Aporte (`FR-004`, `FR-005`)**:
    1. Validações estritas: `input_unit_price > 0`, `input_gross_amount > 0`, `input_fee_amount >= 0`, `input_fee_amount < input_gross_amount` e `operation_date <= LocalDate.now(referenceZone)` (sem datas futuras).
    2. Dedução automática de taxa: `net_invested_in_currency = input_gross_amount - input_fee_amount`.
    3. Quantidade líquida adquirida (invariante à moeda): `net_quantity = net_invested_in_currency / input_unit_price` (`scale = 8`, `RoundingMode.HALF_EVEN`), rejeitando operações cuja quantidade líquida arredondada seja `<= 0`.
    4. Normalização canônica em `USD`: toda operação persiste tanto os valores originais na moeda de entrada (`input_currency`, `fx_rate_to_usd`, `input_unit_price`, `input_gross_amount`, `input_fee_amount`) quanto seus equivalentes canônicos em `USD` (`unit_price_usd`, `gross_amount_usd`, `fee_amount_usd`, `net_invested_usd`). O **custo efetivo do lote** contabilizado no `Total de Aportes` é `gross_amount_usd` (o total efetivamente desembolsado pelo investidor, refletindo o custo efetivo sobre a quantidade líquida após dedução da taxa conforme premissa da especificação).
  - **Custo Médio Proporcional em Retiradas (`FR-009`, Clarification #2)**:
    1. Eventos são ordenados por `(operation_date ASC, event_type_rank ASC [CONTRIBUTION=0, WITHDRAWAL=1], created_at ASC, id ASC)`.
    2. Aporte: `qty += lot.netQuantity`; `costBasisUsd += lot.grossAmountUsd`; `avgPriceUsd = costBasisUsd / qty`.
    3. Retirada: `soldQty = withdrawal.amountUsd / withdrawal.unitPriceUsd` (`scale = 8`, `RoundingMode.HALF_EVEN`). Se `soldQty > qty`, a operação é bloqueada com `NegativeNetBalanceException` (`422`). Caso `soldQty == qty` (zeragem total), `qty = 0` e `costBasisUsd = 0` (movendo o ativo para **Posições Encerradas** mantendo o último `avgPriceUsd` apenas para auditoria). Em retirada parcial (`soldQty < qty`), `costRemoved = soldQty × avgPriceUsd`, `costBasisUsd -= costRemoved`, `qty -= soldQty` e **`avgPriceUsd` permanece rigorosamente inalterado**.
  - **Invariante Exata no Cabeçalho e Conversão de Exibição (`FR-001`, `FR-003`, `SC-002`)**:
    - Em moeda canônica USD: `currentBalanceUsd = qty × currentQuoteUsd`; `profitLossUsd = currentBalanceUsd - costBasisUsd`; `profitLossPct = (profitLossUsd / costBasisUsd) × 100`.
    - Na moeda de exibição selecionada (`USD`, `BRL` ou `EUR`) com taxa vigente `fxRate`:
      - `totalContributedDisplay = round2(costBasisUsd × fxRate)` (ou escala adaptativa até 8 casas para preços unitários `< 1.00`)
      - `currentBalanceDisplay = round2(currentBalanceUsd × fxRate)`
      - `profitLossDisplay = currentBalanceDisplay - totalContributedDisplay`
      - Essa derivação por subtração após o arredondamento final garante **100% de exatidão visual da equação `Saldo Atual = Total de Aportes + Lucro/Prejuízo`** em qualquer moeda, sem desvio de `0,01` por arredondamento independente, enquanto `profitLossPct` e `allocationPct` permanecem **matematicamente invariantes** entre `USD`, `BRL` e `EUR`.
- **Rationale**: O *ledger replay* determinístico elimina dessincronização quando lotes retroativos são inseridos, editados, reatribuídos de carteira ou excluídos (`FR-008`), e garante exatamente a mesma validação de saldo líquido não-negativo tanto no nível do ativo consolidado quanto no nível de cada carteira de origem (incluindo `Sem Carteira`).
- **Alternatives Considered**:
  - *Persistir colunas mutáveis `avg_price`/`total_invested` incrementais em tabela de posição*: Rejeitado — vulnerável a deriva acumulada ao editar/excluir lotes históricos no meio da linha do tempo.
  - *FIFO / LIFO*: Explicitamente descartado pela Clarification #2 (Custo Médio Proporcional sobre posição aberta).
  - *`double`/`float` com formatação de exibição*: Proibido pelo Princípio II (NON-NEGOTIABLE).

---

## 3. Atualização Automática em Ciclo Fixo de 60s, Reuso de Cotações e Câmbio `USD`/`BRL`/`EUR`

- **Decision**: Implementar atualização automática de cotações com intervalo fixo de **60 segundos** (`FR-002`, Clarification #4) baseada em **cache compartilhado no backend (Caffeine L1 via Spring Cache, TTL 60s, pronto para Redis)** alimentado exclusivamente por fontes 100% gratuitas via portas públicas do kernel `shared` e dos módulos proprietários `radar` (`002`) e `stocks` (`004`):
  - **Criptomoedas (24/7)**: Consome snapshots do cache compartilhado de 60s alimentado por **Binance Public Data** (`https://data-api.binance.vision/api/v3/ticker/24hr`, peso 40/min = `0,67%` do limite gratuito de 6.000/min, sem API key). Fallback automático via **CoinGecko Demo API** (`/coins/markets` / `/simple/price`) para moedas fora da Binance (ex.: tokens de baixa capitalização rank 2000–3000+).
  - **Ações Americanas (Pregão NYSE/Nasdaq em `America/New_York` + Fechamento)**: Consome cotações via `StocksQuotePort` (`004`) / cache compartilhado de 60s para o conjunto distinto de tickers detidos/favoritados no Portfólio, combinando **Yahoo Finance batch (`v7/finance/quote`)** e **Finnhub Free Tier** (`60 req/min`, usando ~10–20 req/min apenas durante o pregão regular). Fora do pregão regular (noites, finais de semana e feriados NYSE/Nasdaq), o sistema serve a última cotação válida de fechamento sem gastar cota gratuita (`Edge Case 10`).
  - **Câmbio (`USD`, `BRL`, `EUR`)**: Consome `FxRatePort` (`shared`), atualizado a cada 15 min via **AwesomeAPI Economia** (`USD-BRL`, `EUR-BRL`, `EUR-USD` — `<3%` do limite gratuito) com fallback em **Frankfurter / BCE** (`https://api.frankfurter.dev/v1`, ilimitado fair-use, também utilizado para taxa cambial histórica em aportes retroativos em `BRL`/`EUR`).
  - **Resiliência e *Stale-While-Revalidate* (`Edge Case 11`, Gate G5)**: Todas as chamadas externas são encapsuladas nos adaptadores de `shared`/`radar`/`stocks` com **Resilience4j 2.4.0** (`CircuitBreaker`, `TimeLimiter`, `Retry` com backoff exponencial + jitter). Em falha transitória de cotação ou câmbio, o Portfólio retorna o último snapshot válido entregue pelas portas proprietárias (`CryptoMarketDataPort` em `002`, `StocksQuotePort` em `004` e `FxRatePort` sobre `sh_fx_rates` em `shared`) com `stale: true`, `quotesAsOf` e `fxAsOf` explícitos em UTC (`TIMESTAMPTZ`), permitindo que o frontend exiba indicador discreto de defasagem e tente novamente no próximo ciclo de 60s sem interromper o uso.
  - **Sincronização da Barra de Contagem Regressiva no Frontend**: O componente `AutoRefreshBar` utiliza contador visual contínuo de 60 segundos acoplado ao `refetchInterval: 60_000` do **TanStack Query 5.108.4** (com `refetchIntervalInBackground: false` para economizar recursos em abas inativas e revalidação imediata ao retomar foco), cancelando requisições sobrepostas via `AbortSignal` para evitar race conditions em trocas rápidas de moeda, classe ou filtro de carteiras.
- **Rationale**: Zera chamadas externas por clique/sessão do usuário (evita esgotamento de cota com múltiplos usuários ou abas abertas), respeita integralmente a proibição de chamadas duplicadas do Princípio IV e entrega latência `< 200ms` p95 nas atualizações de 60s.
- **Alternatives Considered**:
  - *WebSockets diretos do navegador para Binance/Finnhub*: Rejeitado — exporia chaves gratuitas (`FINNHUB_API_KEY`) no cliente (violando Princípio III), violaria CSP (`connect-src 'self'`) e duplicaria tráfego de rede fora do controle do backend.
  - *Poller dedicado dentro do módulo `portfolio` consultando APIs de mercado diretamente*: Rejeitado — viola Princípio IV (reuso centralizado sem chamadas duplicadas).

---

## 4. Curva de Rentabilidade Histórica (`Semanal`, `Mensal`, `Anual`, Filtro por Ativo e Modo Expandido)

- **Decision**: Calcular a série de rentabilidade percentual histórica (`FR-021`) combinando o livro de operações (`pf_contributions` + `pf_withdrawals` filtrado pelas carteiras e ativos visíveis) com os preços históricos de fechamento diário obtidos exclusivamente via portas públicas dos módulos proprietários — **`CryptoMarketDataPort.getOhlcvCandles(symbol, RadarTimeframe.D1, limit)`** (`002-radar`) para Cripto e **`UsStocksMarketDataPort.getDailyOhlcvHistory(ticker, fromDate, toDate)`** (`004-stocks`) para Ações Americanas — acelerado por snapshots pré-computados na hipertabela TimescaleDB `pf_profitability_snapshots` (com `owner_id` + RLS e invalidação seletiva quando lotes/retiradas são criados, editados ou excluídos).
  - **Janelas de Granularidade**:
    - `WEEKLY` (Semanal): últimos 7 dias corridos (pontos diários; ou 24h horários quando disponível para Cripto).
    - `MONTHLY` (Mensal): últimos 30 dias corridos (pontos diários).
    - `YEARLY` (Anual): últimos 365 dias corridos (pontos diários agregáveis por semana em telas mobile).
  - **Regra de Histórico Curto (`Edge Case 8`)**: O início efetivo da curva é sempre `effectiveStartDate = max(windowStartDate, firstOperationDate)`. Se o primeiro aporte do ativo ou portfólio ocorreu há 10 dias e o usuário escolhe `MONTHLY` ou `YEARLY`, a API retorna apenas os pontos reais a partir da data do primeiro aporte (junto com `truncatedToFirstContribution: true` e `firstContributionDate`), evitando lacunas enganosas ou retas zeradas artificiais.
  - **Fórmula por Ponto Temporal `t`**:
    - `returnPct(t) = ((qty(t) × closePriceUsd(t) - costBasisUsd(t)) / costBasisUsd(t)) × 100` (em `BigDecimal`, `scale = 4`).
    - Suporta visão comparativa (múltiplas linhas de ativos ativos + linha consolidada opcional) e filtro de **ativo único** (`assetId`), mantendo respeito estrito ao filtro multi-carteiras e à privacidade em duas camadas.
  - **Visualização e Modo Expandido no Frontend**: Renderizado com **TradingView Lightweight Charts 5.3.0** utilizando exclusivamente a API v5 (`chart.addSeries(LineSeries, options)` — jamais `addLineSeries`), com suporte a tecla `ESC` e botão dedicado **"Voltar ao Portfólio"** no modo `Visualização Expandida`, preservando integralmente filtros de carteira, moeda e privacidade. Para o gráfico de **Distribuição / Alocação** (`FR-020`), utiliza componente SVG acessível leve em React (sem `dangerouslySetInnerHTML`) somando exatamente `100,00%` (com ajuste do resíduo de `0,01%` no maior slice via algoritmo *Largest Remainder Method* em `BigDecimal`).
- **Rationale**: Reaproveita o histórico OHLCV já mantido no TimescaleDB pelos módulos `radar`/`stocks`, suporta aportes retroativos instantaneamente (`FR-005`) e oferece zoom/crosshair financeiro profissional no modo expandido com bundle mínimo.
- **Alternatives Considered**:
  - *Armazenar apenas snapshots ao vivo daqui para frente sem backfill*: Rejeitado — quebraria a exigência de rastreabilidade histórica imediata para aportes retroativos (`US1 Scenario 1`, `FR-005`).
  - *Recharts / Chart.js para séries financeiras*: Rejeitado em favor da padronização com TradingView Lightweight Charts 5.3.0 já adotado em `002`, `004` e `006`.

---

## 5. Privacidade em Duas Camadas (Projeção Server-Side + UI Anti-Inferência)

- **Decision**: Implementar a privacidade em duas camadas (`FR-016`, `FR-017`, `SC-006`) de forma **persistida por `owner_id`** e **enforced no backend** (`PrivacyProjectionService` na camada `domain`):
  - **Camada 1 (Individual por Ativo)**: `pf_asset_settings.hideable` (`BOOLEAN NOT NULL DEFAULT FALSE`), alternado via `PUT /api/v1/portfolio/assets/{assetId}/privacy`.
  - **Camada 2 (Olho Mestre Global)**: `pf_view_preferences.master_privacy_enabled` (`BOOLEAN NOT NULL DEFAULT FALSE`), alternado via `PUT /api/v1/portfolio/privacy/master`.
  - **Projeção Anti-Inferência**: Quando `master_privacy_enabled = true`, o serviço de domínio exclui todos os ativos com `hideable = true` antes de calcular os indicadores do cabeçalho (`Total de Aportes`, `Saldo Atual`, `Lucro/Prejuízo`), a tabela `Panorama Geral`, o gráfico de `Distribuição / Alocação` (recalculado para 100% entre os ativos visíveis) e o gráfico de `Rentabilidade Histórica`. Nenhum valor monetário dos ativos ocultos trafega nos payloads desses endpoints enquanto o olho mestre estiver ativo (apenas `privacyActive: true` e `hiddenAssetCount: N` para feedback de UI quando todos os ativos estiverem ocultos).
  - **Gestão dos Olhos Individuais**: Os controles de marcação individual (`hideable`) são editáveis com o olho mestre desligado; ao desligar o olho mestre, todos os ativos e totais reais reaparecem instantaneamente sem nenhuma perda ou mutação contábil.
- **Rationale**: Impede inferência de saldo oculto tanto visualmente (subtração mental de totais) quanto por inspeção de rede no navegador, atendendo integralmente `FR-017` e o Princípio III (defesa em profundidade).
- **Alternatives Considered**:
  - *Ocultação apenas em estado local do React (CSS/filtro client-side)*: Rejeitado — exporia saldos reais no JSON de rede e perderia a configuração de ativos ocultáveis ao recarregar a página ou trocar de dispositivo.

---

## 6. Exclusão Não-Destrutiva de Carteiras (`Sem Carteira`) e `Posições Encerradas`

- **Decision**:
  - **Exclusão Não-Destrutiva (`FR-015`, Clarification #5)**: O relacionamento `wallet_id` em `pf_contributions` e `pf_withdrawals` é `UUID NULL` (onde `NULL` representa a classificação virtual **`Sem Carteira`**). Ao excluir uma carteira (`DELETE /api/v1/portfolio/wallets/{walletId}`), a aplicação executa em **única transação ACID**:
    1. Reclassifica todos os lotes de aporte (`pf_contributions`) da carteira para `wallet_id = NULL`;
    2. Reclassifica todas as retiradas (`pf_withdrawals`) da carteira para `wallet_id = NULL`;
    3. Remove exclusivamente o registro da carteira em `pf_wallets` (com `ON DELETE SET NULL` na FK como rede de segurança adicional no PostgreSQL) e remove o `walletId` de `pf_view_preferences.selected_wallet_ids`.
  - **Retirada Direta de `Sem Carteira` (`FR-009`, Clarification #5)**: O endpoint `GET /api/v1/portfolio/assets/held` expõe o saldo disponível por carteira **incluindo** o bucket explícito `unassigned` (`walletId: null`, rótulo `"Sem Carteira"`) sempre que `netQuantity > 0` naquela classificação, permitindo que `POST /api/v1/portfolio/withdrawals` aceite `walletId: null` com a mesma verificação estrita de saldo disponível no bucket `Sem Carteira`.
  - **Filtro Multi-Carteiras (`FR-014`)**: Por padrão (`selected_wallet_ids` vazio e `include_unassigned = true`), consolida todas as carteiras + `Sem Carteira`. Quando o usuário aplica um filtro ativo, a API exige seleção de ao menos uma carteira (ou `Sem Carteira`), retornando `422` se nenhuma origem for selecionada; se a carteira selecionada não possuir aportes na classe ativa, retorna resposta vazia limpa (`200 OK` com lista vazia e KPIs zerados, sem erro).
  - **Posições Encerradas (`FR-006`, Clarification #5, `Edge Case 7`)**: Ativos cujo *ledger replay* termina com `netQuantity == 0` (com `>= 1` operação histórica) são automaticamente segregados da lista principal (`GET /api/v1/portfolio/overview`) e do gráfico de Distribuição, ficando consultáveis sob demanda em `GET /api/v1/portfolio/positions/closed` com acesso integral ao seu `Detalhamento dos Aportes` (`GET /api/v1/portfolio/positions/{assetId}/ledger`).
- **Rationale**: Garante zero perda de dados patrimoniais, integridade contábil por carteira após exclusões e visão principal limpa sem comprometer auditoria histórica.
- **Alternatives Considered**:
  - *Soft-delete na carteira mantendo `wallet_id` apontando para carteira oculta*: Rejeitado — impediria o usuário de reusar o nome da carteira excluída (`UNIQUE (owner_id, normalized_name)`) e contradiria a reclassificação explícita para `Sem Carteira`.
  - *Bloquear exclusão de carteiras com aportes*: Explicitamente rejeitado por `FR-015`.

---

## 7. Favoritos Unificados via `shared` (`portfolio` ↔ `radar`), Sentimento Cripto e Tendência

- **Decision**:
  - **Favoritos Unificados Acíclicos (`FR-019`, Gate G1)**: Como `portfolio` já depende de `radar :: api` para cotações 60s, tendência e sentimento cripto, `radar` não pode depender de `portfolio` sem violar `ApplicationModules.verify()` (ciclo `portfolio <-> radar`). Portanto, os favoritos unificados residem na tabela **`sh_user_favorites`** (`V006` no núcleo aberto `shared`, com `owner_id` + `FORCE ROW LEVEL SECURITY` sob `app_user`) exposta por **`com.cryptostocks.shared.port.FavoritePort`** e sincronizada via **`com.cryptostocks.shared.event.FavoriteToggledEvent`**.
    - O módulo `portfolio` delega integralmente os endpoints `/api/v1/portfolio/favorites/**` a `FavoritePort` (mapeando `AssetClass.CRYPTO` → `MarketType.CRYPTO` e `AssetClass.US_STOCK` → `MarketType.US_STOCK` na camada de adaptador) e escuta `FavoriteToggledEvent` para invalidação reativa de cache, garantindo **sincronização bidirecional instantânea** com `002-radar`, **zero duplicação de tabelas** (mantendo o módulo `portfolio` enxuto em **7 tabelas `pf_*`** no bloco `V010`–`V017`, com `V018`–`V019` reservados e política pós-faixa `V019_1__...`) e **grafo Spring Modulith 100% acíclico**.
  - **Tendência e Sentimento Cripto (`FR-006`, `FR-022`, `FR-023`, `Edge Case 1`)**:
    - O indicador de **Tendência** no Panorama Geral é lido via porta pública (`RadarSnapshotQueryPort` para Cripto; `StocksQuotePort` / sinal de tendência para Ações EUA), degradando graciosamente para `UNAVAILABLE` quando o ativo não pertence ao universo monitorado (ex.: cripto fora do Top 250).
    - O painel de **Sentimento** (`GET /api/v1/portfolio/sentiment`) opera exclusivamente em `assetClass = CRYPTO`, combinando sentimento de mercado (`Alternative.me` Fear & Greed + sinais derivados do `radar` para criptoativos elegíveis no Top 250). Para moedas de baixa capitalização (`marketCapRank == null || marketCapRank > 250`, ex.: rank 2000–3000+), o serviço **omite graciosamente** o card de pontuação do ativo (contabilizando apenas em `omittedLowCapCount` para telemetria silenciosa), jamais lançando exceção ou quebrando a renderização dos demais ativos. Em `US_STOCK`, o endpoint retorna `applicable: false` e lista vazia.
    - Todas as superfícies informativas carregam obrigatoriamente aviso não-consultivo (`disclaimer`) proibindo qualquer linguagem imperativa de compra ou venda (**Princípio VI / Gate G8**).
- **Rationale**: Respeita 100% as fronteiras Spring Modulith verificadas por `ApplicationModules.verify()` e cumpre a omissão graciosa para moedas de baixa capitalização (`SC-008`).
- **Alternatives Considered**:
  - *Manter favoritos duplicados em `pf_favorites` e `rd_favorites` sincronizados por batch*: Rejeitado — gera divergência de estado e violaria o princípio de fonte única de verdade.
  - *Consultar API externa de sentimento paga (Santiment/LunarCrush) para rank 2000–3000+*: Rejeitado — viola Princípio IV (fontes 100% gratuitas) e contradiz `FR-022` (omissão graciosa).

---

## 8. Hardening OWASP ASVS Nível 2, `owner_id` + RLS, Idempotência e Prontidão para Login Futuro

- **Decision**: Aplicar desde o primeiro commit do módulo `001` todos os controles do Princípio III e `shared-tech-research.md`:
  - **Titularidade e RLS (`FR-024`, Gate G3)**: Todas as **7 tabelas `pf_*`** (incluindo `pf_idempotency_record` em `V017__portfolio_idempotency.sql`) possuem `owner_id UUID NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` indexado e política `AS RESTRICTIVE FOR ALL TO app_user` com `FORCE ROW LEVEL SECURITY` baseada em `NULLIF(current_setting('app.current_owner_id', true), '')::UUID`. Na Fase 1 (sem login), `OwnerContextPort` (via `ScopedValue<UUID>`) retorna o UUID padrão da instância e `RlsJpaTransactionManager` executa `set_config('app.current_owner_id', ?, true)` em cada transação (`spring.jpa.open-in-view=false`). Na Fase 2, basta vincular o `sub` do JWT/OAuth2 ao `ScopedValue` sem alterar tabelas nem lógica de domínio.
  - **Idempotência Transacional em Mutações Financeiras (`Idempotency-Key` + `pf_idempotency_record`)**: As operações de criação financeira e de carteiras (`POST /api/v1/portfolio/contributions`, `POST /api/v1/portfolio/withdrawals` e `POST /api/v1/portfolio/wallets`) exigem o cabeçalho HTTP `Idempotency-Key` (UUID v4), alinhado ao padrão de `003-monitor-alertas`. O serviço `IdempotencyGuardService` calcula o hash SHA-256 (`CHAR(64)`) do JSON canônico da requisição e persiste `(owner_id, idempotency_key, operation_type, request_payload_sha256, http_status, response_body, created_at_utc, expires_at_utc)` em `pf_idempotency_record` (`V017__portfolio_idempotency.sql`, TTL padrão de 24h) na **mesma transação ACID** da mutação principal:
    - Reenvio com a mesma chave e hash SHA-256 idêntico → replay determinístico (`200`/`201`) retornando o exato `response_body` original sem duplicar lotes, retiradas ou carteiras.
    - Reenvio com a mesma chave e hash SHA-256 divergente → rejeição com `409 Conflict` em RFC 9457 `ProblemDetail` (`code: "IDEMPOTENCY_CONFLICT"`), preservando o ledger intacto.
    - Ausência ou formato não-UUID do cabeçalho `Idempotency-Key` → rejeição com `400 Bad Request` (`code: "VALIDATION_ERROR"`).
  - **DTOs Imutáveis e Validação Estrita (`FR-025`, Gate G4)**: Zero entidades `@Entity` nos controllers; 100% de entrada/saída via Java `record` com `@Valid` (`@NotNull`, `@NotBlank`, `@Size`, `@DecimalMin`, `@PastOrPresent`).
  - **Sanitização Anti-XSS e Anti-Log Injection**: Nomes de carteiras (`<= 80` chars), anotações de ativo (`<= 2000` chars) e anotações de lote (`<= 1000` chars) passam pelo `TextSanitizerPort` (`OWASP Java HTML Sanitizer 20261110.1` com `PolicyFactory` estritamente texto puro + remoção de caracteres de controle ASCII + normalização Unicode NFC) antes da persistência; no frontend React, zero uso de `dangerouslySetInnerHTML`/`innerHTML`.
  - **Anti-SQLi**: 100% consultas parametrizadas (Spring Data JPA / JPQL tipado) + `SortWhitelistResolver` baseado em enum explícito (`PortfolioSortField`) para ordenação dinâmica (`page`, `size`, `sort`).
  - **Rate Limiting (Bucket4j `8.22.0`)**: Aplicado no filtro global (`120 req/min` leitura, `30 req/min` mutações em `/api/v1/portfolio/**`), retornando `429 Too Many Requests` em RFC 9457 `ProblemDetail` + `Retry-After`.
  - **Cabeçalhos de Segurança (Spring Security 7)**: `Content-Security-Policy` estrito (sem `unsafe-inline`/`unsafe-eval` em scripts), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer` (conforme Constituição Princípio III), `Permissions-Policy` restritiva, `Strict-Transport-Security` (HTTPS), CORS com allowlist explícita e Actuator limitado a `health`/`info` em rede interna.
  - **Escopo Estritamente Não-Custodial (Clarification #3, Gate G8)**: Nenhuma tabela, DTO, variável de ambiente ou endpoint de credencial de corretora ou sincronização automática de DCA é criado nesta feature.
- **Rationale**: Garante conformidade integral com OWASP ASVS Nível 2 na Fase 1 aberta, proteção *exactly-once* contra duplicidade de lançamentos financeiros em retentativas de rede e migração zero-downtime para autenticação multiusuário na Fase 2.
- **Alternatives Considered**:
  - *Adiar `owner_id` e RLS para a Fase 2*: Proibido pela Constituição (Princípio III — NON-NEGOTIABLE) e pela Clarification #1.
  - *Armazenar chaves de idempotência apenas em memória (Caffeine)*: Rejeitado — perderia proteção contra duplo envio após restart da instância ou em múltiplas réplicas; a persistência transacional em `pf_idempotency_record` garante atomicidade ACID junto ao ledger.
  - *Sanitizar texto apenas no frontend*: Rejeitado — facilmente contornado por chamadas diretas à API REST.
