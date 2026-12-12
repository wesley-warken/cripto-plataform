# Phase 0 — Pesquisa Técnica e Decisões Arquiteturais: Bubble (`005-bubble-heatmap`)

**Feature**: `005-bubble-heatmap` — Bubble: Mapa Visual Interativo de Mercado em Bolhas  
**Módulo Spring Modulith**: `com.cryptostocks.bubble`  
**Data**: `2026-11-26`  
**Base Canônica**: `shared-tech-research.md` (versões estáveis 2026 verificadas) e `.specify/memory/constitution.md` v1.0.0 (`G1`–`G8`)

> Todos os pontos técnicos e arquiteturais em aberto foram integralmente resolvidos nesta fase, sem pendências.

---

## 1. Estratégia 100% Gratuita para o Universo Top 100 B3 e Matemática de Cotas

### Decision
Adotar uma arquitetura de ingestão **híbrida e exclusivamente gratuita** restrita ao mercado **B3** (reaproveitando integralmente Top 250 Cripto de `002 radar` e Top 200 Ações EUA de `004 stocks` sem chamadas externas duplicadas), composta por três fontes públicas gratuitas com papéis complementares:

1. **Fonte Primária de Cotações Intradiárias Top 100 B3 (cadência 30 min em pregão)**: `brapi.dev` via endpoint em lote **`GET https://brapi.dev/api/quote/list?type=stock&sortBy=volume&sortOrder=desc&limit=100`** (retorna até 100 ações B3 mais líquidas em **1 única requisição HTTP**, incluindo preço em `BRL`, variação diária `24h`, volume financeiro, capitalização de mercado, nome, setor e URL de logotipo).
2. **Fonte Autoritativa Diária de Universo Líquido B3 (1×/dia útil às 09:00 BRT)**: API pública oficial da B3 **`GetPortfolioDay`** (`https://sistemaswebb3-listados.b3.com.br/indexProxy/indexCall/GetPortfolioDay/{payloadBase64}`) para os índices **`IBXX` (IBrX-100)** e **`IBOV` (Ibovespa)**, usada para validar tickers legítimos de ações/units líquidas e excluir ruídos (BDRs `34/35/39`, FIIs imobiliários e papéis ilíquidos).
3. **Motor de Deltas Multi-Janela (`1h`, `24h`, `1w`, `1m`) + Backfill Cold-Start**:
   - **TimescaleDB (`bb_b3_quote_snapshot`)**: persiste 1 snapshot por ativo B3 a cada ciclo de 30 minutos em pregão (retenção de 60 dias), permitindo calcular deterministicamente em `BigDecimal` as variações `1h`, `24h`, `1w` (~7 dias corridos / 5 pregões) e `1m` (~30 dias corridos / 21 pregões) tanto de preço quanto de capitalização de mercado.
   - **Yahoo Finance `.SA` (Backfill Noturno 1×/dia + Fallback Secundário)**: `https://query1.finance.yahoo.com/v8/finance/chart/{TICKER}.SA?range=1mo&interval=1d` (executado 1×/noite após fechamento B3 com rate limit conservador para garantir histórico `1w`/`1m` desde o Dia 1 de implantação) e `v7/finance/quote` em 2 lotes de 50 tickers `.SA` apenas como fallback caso `brapi.dev` atinja degradação temporária.

### Orçamento Matemático de Cota Gratuita (Prova de Sustentabilidade — Gate G5)

| Fonte Gratuita | Limite Gratuito Verificado | Consumo Planejado pelo Módulo `bubble` | Percentual da Cota |
|---|---|---|---|
| `brapi.dev` (`/api/quote/list`) | **15.000 req/mês** (sem chave obrigatória; `BRAPI_TOKEN` opcional via env) | 1 chamada/ciclo × 16 ciclos/dia útil (pregão regular de ~7–8h a cada 30 min) × 22 dias úteis/mês = **352 req/mês** (+ 1 fechamento consolidado às 18:15 BRT = **374 req/mês**) | **`2,35%` (`2,49%` com fechamento)** |
| B3 `GetPortfolioDay` (`IBXX`/`IBOV`) | Público sem autenticação (uso cortês) | 2 chamadas/dia útil (09:00 BRT) × 22 dias úteis = **44 req/mês** | **< 0,1%** |
| Yahoo Finance `.SA` (backfill `1mo` + fallback) | ~2.000 req/hora/IP (sessão cookie+crumb em cache) | Backfill noturno escalonado: 100 req em janela de 10 min 1×/dia útil (10 req/min) = **~5% do orçamento horário**; em fallback intradiário: 2 chamadas batch/30 min = **4 req/hora (0,2%)** | **<= 5% no pico noturno** |
| Binance / CoinGecko (`Cripto Top 250`) | Gerenciado exclusivamente por `002 radar` | **0 chamadas externas diretas** (reuso via `CryptoMarketDataPort`) | **0% adicional** |
| SEC EDGAR / Yahoo US / Finnhub (`Ações EUA Top 200`) | Gerenciado exclusivamente por `004 stocks` | **0 chamadas externas diretas** (reuso via `UsStocksMarketDataPort`) | **0% adicional** |

### Cálculo Determinístico das 4 Janelas B3 em `BigDecimal`
Todos os cálculos utilizam `BigDecimal` com `MathContext(20, RoundingMode.HALF_EVEN)` (escala de persistência `NUMERIC(10,4)` para percentuais, `NUMERIC(20,8)` para preço e `NUMERIC(28,8)` para market cap):
- **`1h` (somente quando sessão B3 = `OPEN` e há snapshot pós-abertura)**:
  - Busca em `bb_b3_quote_snapshot` o snapshot do mesmo pregão mais próximo de `captured_at <= nowUtc - 55 min` (respeitando `captured_at >= sessionOpenUtc`); na primeira hora do pregão (`10:00`–`11:00 BRT`), usa como referência o primeiro snapshot válido capturado após a abertura (`10:05 BRT`).
  - $\Delta\%_{1h} = \frac{P_{atual} - P_{ref}}{P_{ref}} \times 100$ e $\Delta\text{MCap}_{1h} = \text{MCap}_{atual} - \text{MCap}_{ref}$.
- **`24h/1d`**: utiliza a variação oficial do dia reportada por `brapi.dev` (validada frente ao último fechamento persistido em `bb_b3_quote_snapshot`); $\Delta\text{MCap}_{24h} = \text{MCap}_{atual} - \text{MCap}_{fechamento\_anterior}$ (com fallback proporcional exato $\text{MCap}_{atual} - \frac{\text{MCap}_{atual}}{1 + \Delta\%_{24h}/100}$ durante cold-start quando $\Delta\%_{24h} > -100\%$).
- **`1w` e `1m`**: busca o fechamento regular mais próximo anterior a `nowUtc - 7 dias` (`1w`) e `nowUtc - 30 dias` (`1m`) na hipertabela `bb_b3_quote_snapshot` (alimentada pelo backfill noturno `1mo` desde o Dia 1). Quando `market_cap_brl` estiver ausente para algum ativo pontual, marca `mcap_delta_* = NULL` (`marketCapChangeAvailable = false`) preservando a bolha visível em tamanho mínimo padronizado (Edge Case #6).

### Rationale
- Evita a armadilha crítica verificada em 2026 do endpoint unitário `/api/quote/{ticker}` do `brapi.dev` (limitado a 1 ativo por requisição no plano gratuito, o que consumiria >35.000 req/mês e estouraria a cota de 15.000).
- Mantém consumo em **~2,3% da cota gratuita**, deixando >97% de margem operacional contra retentativas ou picos.
- Elimina 100% de chamadas duplicadas para Cripto e Ações EUA, cumprindo integralmente o Princípio IV e o Portão `G5`.

### Alternatives Considered
- *Consultar `brapi.dev/api/quote/{ticker}` ativo por ativo*: **Rejeitado** — 100 tickers × 16 ciclos × 22 dias = 35.200 req/mês (>230% da cota gratuita).
- *Usar exclusivamente Yahoo Finance `.SA` sem `brapi.dev`*: **Rejeitado** — Yahoo não fornece lista ranqueada oficial das Top 100 líquidas da B3 com capitalização atualizada em 1 chamada; mantido como backfill histórico e fallback secundário.
- *Dependência de provedores pagos (HG Brasil Pro, Polygon, Twelve Data)*: **Rejeitado** — viola o Princípio IV (100% fontes gratuitas).

---

## 2. Máquina de Estados Independente de Sessão de Mercado (`NYSE/Nasdaq` vs. `B3` vs. `Cripto 24/7`)

### Decision
Implementar um serviço de domínio puro (`MarketSessionEvaluator` em `com.cryptostocks.bubble.domain`) sem dependências de framework, guiado exclusivamente por `Clock` UTC injetável, `ZoneId` explícito (`UTC`, `America/New_York`, `America/Sao_Paulo`) e duas fontes autoritativas sem sobreposição nem duplicação:
- **B3**: tabela local `bb_market_calendar_holiday` (`V053`), restrita **exclusivamente à B3** (`CHECK (market = 'B3')`), armazenando feriados nacionais brasileiros, aberturas tardias e janelas estendidas da bolsa brasileira.
- **NYSE/Nasdaq (`US_STOCKS`)**: consumido **estritamente** de `004-stocks-inteligencia` via `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` (que opera sobre `st_us_market_holiday`) — **ZERO duplicação de linhas de feriados dos EUA em `bb_*`**.

#### Regras por Mercado e Estados Finitos (`sealed interface` / `enum MarketSessionStatus`)
1. **`CRYPTO`**:
   - Estado permanente: **`CONTINUOUS_24_7`** (`ZoneId.of("UTC")`).
   - `oneHourZeroed = false`; todas as 4 janelas (`1H`, `24H`, `1W`, `1M`) exibem variações ativas 24/7.
2. **`US_STOCKS` (NYSE / Nasdaq — Fonte Única via `004 stocks`)**:
   - Fuso oficial: `ZoneId.of("America/New_York")` — transições de **Horário de Verão EUA (EST `UTC-5` ↔ EDT `UTC-4`)**, pregão regular (`09:30`–`16:00 ET`), *early closes* (`13:00 ET`, como véspera de Natal, sexta pós-Ação de Graças e 3 de julho) e feriados oficiais NYSE/Nasdaq (New Year's Day, MLK Jr. Day, Presidents' Day, Good Friday, Memorial Day, Juneteenth, Independence Day, Labor Day, Thanksgiving, Christmas) são resolvidos exclusivamente por `004-stocks-inteligencia` sobre `st_us_market_holiday` e entregues ao `bubble` via **`com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`**.
   - **Zero duplicação em `bb_*`**: `bb_market_calendar_holiday` rejeita qualquer linha de `US_STOCKS` (`CHECK (market = 'B3')`). O adaptador `UsStocksModuleAdapter` traduz `UsMarketSessionStatusDto` para o modelo puro de domínio do Bubble (normalizando `AFTER_HOURS` → `CLOSED` para refletir estritamente o pregão regular na janela `1h`) e o `MarketSessionEvaluator` aplica a guarda pós-abertura (`asOfUtc >= currentSessionOpenUtc`).
3. **`B3` (Brasil, Bolsa, Balcão — Calendário Próprio em `bb_market_calendar_holiday`)**:
   - Fuso oficial: `ZoneId.of("America/Sao_Paulo")` (`BRT`, `UTC-3`).
   - Pregão regular padrão: segunda a sexta, **`10:00`–`17:00 BRT`** (e janela estendida de inverno EUA **`10:00`–`17:55 BRT`** de início de novembro a início de março, mais abertura tardia da Quarta-Feira de Cinzas **`13:00`–`17:55 BRT`**, todos modelados declarativamente em `bb_market_calendar_holiday` com `CHECK (market = 'B3')` sem condicionais hardcoded).
   - Feriados nacionais B3 (ex.: Confraternização Universal, Carnaval seg/ter, Sexta-Feira Santa, Tiradentes, Dia do Trabalho, Corpus Christi, Independência, Nossa Senhora Aparecida, Finados, Proclamação da República, Dia da Consciência Negra, Natal, último dia útil sem pregão) armazenados exclusivamente com `market = 'B3'` em `bb_market_calendar_holiday`.

#### Regra de Transição Limpa da Janela `1h` (`FR-010`, `FR-011`, `FR-012`, `SC-004`)
- **`PRE_MARKET`** (dia útil com pregão, `localTime < regularOpen`):
  - `1H`: `oneHourZeroed = true` → todas as bolhas retornam `priceChangePct = "0.0000"`, `marketCapChange = "0.00000000"`, `direction = NEUTRAL` (cinza neutro), `visualWeight = 0.3500` uniforme nas métricas `PRICE_CHANGE` e `MARKET_CAP_CHANGE` e **preservando proporção de porte** quando `metric = MARKET_CAP`.
  - `24H`, `1W`, `1M`: exibem desempenho do último pregão regular encerrado com `referenceCloseAt` explícito em UTC (formatado no fuso de exibição).
- **`OPEN`** (dia útil com pregão, `regularOpen <= localTime < regularClose`):
  - **Guarda anti-dado-obsoleto pós-abertura (`FR-011`)**: mesmo quando o relógio cruza `09:30 ET` ou `10:00 BRT`, o domínio só libera `oneHourZeroed = false` quando existir snapshot válido com `snapshotCapturedAt >= currentSessionOpenUtc`. O agendador dispara uma coleta dedicada 5 minutos após cada abertura (`09:35 ET` e `10:05 BRT`, seguindo de 30 em 30 minutos) para transição limpa sem jamais expor a janela `1h` do dia anterior.
- **`CLOSED`** (sábado, domingo, feriado da bolsa específica ou após `regularClose`):
  - `1H`: `oneHourZeroed = true` (estado neutro zerado `0,0%`, zero banners de erro, indicador contextual de mercado fechado + nome do feriado quando aplicável).
  - `24H`, `1W`, `1M`: ancorados no último pregão regular encerrado com `referenceCloseAt` explícito.

### Rationale
- Resolve 100% dos cenários de dessincronização entre EUA e Brasil (ex.: em novembro/dezembro, a B3 abre às `10:00 BRT = 08:00 ET`, 1h30 antes da NYSE; em feriados exclusivos como Thanksgiving ou Consciência Negra, apenas a bolsa fechada entra em `CLOSED`) preservando **Single Source of Truth** entre `004 stocks` (`st_us_market_holiday`) e `005 bubble` (`bb_market_calendar_holiday` exclusivamente B3).
- O uso de `Clock` injetável permite testar unitariamente todas as fronteiras (pré-abertura `09:29:59 ET`, abertura `09:30:00 ET` sem tick ainda, pós-primeiro tick `09:35:00 ET`, mudança de DST, feriados assimétricos) em milissegundos no JUnit 5.

### Alternatives Considered
- *Duplicar feriados NYSE/Nasdaq dentro de `bb_market_calendar_holiday`*: **Rejeitado** — duplicaria `st_us_market_holiday` de `004-stocks-inteligencia`, quebraria a fonte única da verdade e criaria risco de divergência de calendário entre os módulos; `US_STOCKS` é consumido estritamente via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`.
- *Consultar API externa de calendário em tempo real a cada requisição*: **Rejeitado** — acrescenta latência, risco de falha externa e consumo desnecessário de cota; os feriados oficiais da B3 são versionáveis via Flyway (`V053`, exclusivamente `market = 'B3'`) e os da NYSE/Nasdaq são resolvidos em processo por `004 stocks`.
- *Aplicar flag global de "mercado aberto" compartilhada entre EUA e B3*: **Rejeitado** — viola diretamente `FR-012` e os Edge Cases #1 e #2.

---

## 3. Dimensionamento com Compressão de Outliers (100% `BigDecimal`) e Renderização `d3-force 3.0.1` + `<canvas>` High-DPI

### Decision
Separar a matemática de peso visual (determinística no backend em Java puro `BigDecimal`, zero `double`/`float`) do layout físico e renderização responsiva no navegador (`d3-force@3.0.1` sobre `<canvas>` 2D High-DPI com `devicePixelRatio`):

1. **Compressão Monotônica de Outliers em Java Puro (`BubbleScalePolicy` em `bubble/domain`)**:
   - **Proibição absoluta de `double`/`float` (Princípio II)**: utiliza exclusivamente `BigDecimal` com `MathContext(16, RoundingMode.HALF_EVEN)` e o método nativo `BigDecimal.sqrt(MathContext)` (Java 25).
   - Para métricas baseadas em variação (`PRICE_CHANGE`, `MARKET_CAP_CHANGE`):
     - Calcula a magnitude absoluta $v_i = |x_i|$ de cada ativo da faixa (`<= 100` itens).
     - Se todos os itens estiverem zerados (ex.: `1h` em `PRE_MARKET`/`CLOSED`), atribui peso uniforme `0.3500` a todas as bolhas.
     - Calcula a âncora robusta $A = \max(\text{P75}(v_{>0}), 0.01)$ (percentil 75 das magnitudes positivas, imune a 1–5 outliers extremos).
     - Aplica compressão hiperbólica de raiz quadrada:
       $$w_i = \frac{\sqrt{v_i}}{\sqrt{v_i} + \sqrt{A}} \in [0.0000,\; 1.0000)$$
     - **Comportamento verificado em outlier `+467%` vs. faixa `-5%..+8%` (`SC-005`)**: com $A = 4\%$, um ativo de `+1%` obtém $w = 0,3333$, `+4%` obtém $0,5000$, `+8%` obtém $0,5858$, `+467%` obtém $0,9153$ e `+1000%` obtém $0,9405$. O outlier aparece inequivocamente como a maior bolha do mapa (estritamente monotônico), enquanto nenhuma bolha comum é esmagada nem expulsa da tela.
   - Para a métrica `MARKET_CAP` (razão de ordens de grandeza de até `2.000×`, ex.: BTC `$2 Tri` vs. rank #100 `$1 Bi`):
     - Aplica dupla raiz quadrada ($\sqrt[4]{v_i} = \text{sqrt}(\text{sqrt}(v_i))$) com a mesma compressão hiperbólica: $w_i = \frac{\sqrt[4]{v_i}}{\sqrt[4]{v_i} + \sqrt[4]{A}}$, destacando grandes capitalizações sem tornar o rank #100 ilegível.
   - Para ativos com variação exata `0,0%` ou métrica secundária ausente (`marketCapChangeAvailable = false`): $w_i = 0.0000$, mapeado ao raio mínimo garantido (`rMin`).

2. **Renderização `<canvas>` High-DPI + Simulação Física `d3-force@3.0.1` no Frontend**:
   - **Nota sobre coordenadas de tela**: `d3-force` calcula exclusivamente coordenadas geométricas de pixels `(x, y, r)` na GPU/Canvas 2D — **nenhum cálculo financeiro** (preço, percentual, variação ou soma de market cap) é feito em ponto flutuante no frontend; os rótulos exibidos são formatados diretamente a partir das strings decimais exatas serializadas pelo backend (`WRITE_BIGDECIMAL_AS_PLAIN`).
   - **Escala Responsiva Baseada em Área Útil**:
     - Dado o viewport `(W, H)` observado via `ResizeObserver`, calcula `rMin` (`22px` desktop / `18px` mobile) e `rMax = min(W, H) * 0.19` e aplica um fator global de normalização de empacotamento $\alpha = \min\left(1, \sqrt{\frac{0,62 \cdot W \cdot H}{\sum \pi r_i^2}}\right)$ para manter taxa de ocupação $\le 62\%$ (bem abaixo do limite hexagonal teórico de $78\%$), impedindo expulsão de bolhas fora das bordas.
     - Em smartphones compactos (ex.: `375×667`), o container do canvas mantém altura mínima adaptativa (`min-h-[540px]` em retrato, `min-h-[420px]` em paisagem) sem rolagem horizontal (`overflow-x-hidden`), garantindo que 100 bolhas permaneçam legíveis e tocáveis.
   - **Física e Anticolisão Sem Sobreposição de Rótulos (`FR-008`)**:
     - Forças combinadas: `forceCenter(W/2, H/2)`, `forceX(W/2).strength(0.05)`, `forceY(H/2).strength(0.05)` (ajustada pela razão de aspecto), `forceCollide(d => d.radius + 3).iterations(4)` e *clamping* explícito de fronteira a cada tick (`x ∈ [r+4, W-r-4]`, `y ∈ [r+4, H-r-4]`).
     - Pré-aquecimento síncrono de ~60 ticks em troca de filtro (`simulation.tick(60)`) seguido de amortecimento suave a 60 FPS para estabilidade visual em **< 300ms** (cumprindo com folga `SC-002` < 2s).
     - Tipografia proporcional ao raio com `ctx.measureText` para garantir que ticker + valor com sinal (`+`, `-`, `0,0%`) caibam dentro da corda interna (`1,65 × r`) sem jamais transbordar sobre bolhas vizinhas.
   - **Acessibilidade Completa (Teclado, Leitor de Tela e Toque)**:
     - Hit-testing espacial (`O(n)` para `n <= 100`, <0,05ms por evento de ponteiro/toque) acoplado a uma camada semântica paralela acessível por teclado (`role="listbox"` / botões focáveis sincronizados por posição de ranking com `aria-label` descritivo e suporte a `Enter`/`Space` para abrir inspeção e `Escape` para fechar o painel).
     - Cores direcionais (tons de verde para alta, vermelho para queda, cinza neutro para `0,0%`) sempre acompanhadas de sinal numérico explícito (`+`, `-`, `0,0%`) e contraste WCAG AA.

### Rationale
- Em 100 nós em colisão contínua, `<canvas>` High-DPI sustenta 60 FPS constantes inclusive em celulares intermediários, ao contrário de 100 grupos `<svg><circle><text>` manipulados no DOM a cada frame.
- Manter a compressão de outliers no domínio Java em `BigDecimal` permite cobertura de teste unitário determinístico (`+467%`, `+1000%`, `-90%`, `0,0%`) independente de navegador.

### Alternatives Considered
- *SVG puro com React/D3*: **Rejeitado** — queda de FPS perceptível em mobile durante redimensionamento, rotação e trocas rápidas de filtro.
- *Treemap retangular (ECharts/Recharts)*: **Rejeitado** — a especificação exige explicitamente mapa visual em bolhas orgânicas (`FR-001`–`FR-008`).
- *`Math.log` em `double` no backend Java*: **Rejeitado** — viola a proibição não-negociável de `double`/`float` do Princípio II; `BigDecimal.sqrt` com compressão hiperbólica oferece resultado superior sem ponto flutuante binário.

---

## 4. Prevenção de Condições de Corrida em Trocas Rápidas, Cache L1/HTTP e Reuso Inter-Módulos

### Decision
1. **Cancelamento Determinístico no Cliente (`FR-014`, `SC-006`)**:
   - Todas as consultas a `GET /api/v1/bubble/map` e `GET /api/v1/bubble/assets/{market}/{symbol}` utilizam **TanStack Query `5.108.4`** passando o `AbortSignal` nativo do `queryFn` para a `fetch` API, acrescido de um identificador monotônico de seleção ativa no estado React.
   - Em 5+ trocas rápidas dentro de 3 segundos (mercado, janela, métrica, faixa), requisições intermediárias em voo são canceladas via `AbortController.abort()` e eventuais respostas residuais fora da chave ativa são descartadas antes de atingir o renderer `<canvas>`.
   - Durante a transição, um indicador leve não-destrutivo (`aria-busy="true"`) preserva as dimensões do canvas e mantém os controles clicáveis.
2. **Projeção Materializada de 30 min + Cache L1 Caffeine + `ETag` Condicional**:
   - Um agendador desacoplado (`BubbleRefreshScheduler`) materializa a cada **30 minutos** (e 5 min após abertura de NYSE/B3) o estado normalizado dos 3 mercados em `bb_bubble_snapshot`, consumindo:
     - `CryptoMarketDataPort` de `002 radar` (Top 250 Cripto);
     - `UsStocksMarketDataPort` de `004 stocks` (Top 200 EUA);
     - `B3IngestionService` próprio (Top 100 B3 via `brapi.dev` + `bb_b3_quote_snapshot`).
   - As leituras REST nunca tocam APIs externas: consultam `bb_bubble_snapshot` com `@Transactional(readOnly = true)` protegido por **Spring Cache + Caffeine `3.3.1`** (`bubbleMapCache`, `bubbleDetailCache`, `bubbleSessionsCache`, TTL 60s, Redis-ready via perfil `redis`).
   - **Cabeçalhos HTTP `ETag` + `Cache-Control` alinhados à cadência de 30 min sem travar aberturas de pregão**:
     - `ETag` derivado de `(market, timeframe, metric, appliedRankRange, sessionStatus, snapshotCapturedAt)`.
     - `Cache-Control: public, max-age=60, stale-while-revalidate=1740` (cobrindo a janela de 30 min com revalidação leve `304 Not Modified` a cada 60s). Isso evita que o cache do navegador congele o estado `PRE_MARKET 0,0%` por até 29 minutos após a abertura oficial da NYSE/B3 (`FR-011`) e garante resposta imediata quando o usuário clica em "Tentar novamente" (`FR-017`).
3. **Degradação Graciosa Isolada por Mercado (`FR-017`, Gate G5)**:
   - Toda chamada de saída do adaptador B3 (`brapi.dev`, B3 `GetPortfolioDay`, Yahoo `.SA`) é protegida por **Resilience4j `2.4.0`** (`CircuitBreaker`, `TimeLimiter` 10s, `Retry` com backoff exponencial + jitter apenas em falhas transitórias 5xx/timeout, `RateLimiter`) e pelo validador anti-SSRF central de `shared` (`OutboundUrlValidator` — apenas `https`, allowlist estrita de domínios, `Redirect.NEVER`, bloqueio de IPs privados/loopback/metadata).
   - Se a fonte de um mercado falhar e houver snapshot válido prévio em `bb_bubble_snapshot`, o sistema serve a última leitura válida (*stale-while-revalidate*) com `stale: true` e timestamp explícito `asOf`.
   - Se não existir nenhuma leitura prévia para o mercado afetado (ex.: cold-start com provedor fora do ar), o endpoint `/api/v1/bubble/map` retorna HTTP `503` com RFC 9457 `ProblemDetail` (`code: "UPSTREAM_UNAVAILABLE"`, podendo incluir o membro de extensão RFC 9457 opcional `market` coberto por `additionalProperties: true`), permitindo que a UI exiba estado amigável com botão **"Tentar novamente"** restrito ao mercado afetado, mantendo `Cripto`, `Ações Americanas` e `Mercado B3` totalmente independentes.
4. **Atalho em 1 Clique no Painel de Inspeção (`FR-009`, Clarificação #2)**:
   - **`CRYPTO`**: o painel retorna `deepLink: { available: true, targetModule: "RADAR_INLINE_CHART", label: "Abrir gráfico rápido", apiPath: "/api/v1/radar/assets/{symbol}/inline-chart", route: "/radar?inlineChart={symbol}" }`. O frontend abre o componente compartilhado `QuickChartModal` (TradingView Lightweight Charts 5.3) sobre o mapa sem perder nenhum filtro ativo do Bubble.
   - **`US_STOCKS`**: o painel retorna `deepLink: { available: true, targetModule: "STOCKS_DETAIL", label: "Abrir Detalhe da Ação", apiPath: "/api/v1/stocks/tickers/{symbol}", route: "/stocks/ticker/{symbol}" }`, navegando em 1 clique para o `Detalhe da Ação` (`004`) via React Router 8.5 preservando o estado de retorno.
   - **`B3`**: `deepLink: { available: false, targetModule: "NONE" }` — inspeção completa e autossuficiente no próprio painel de detalhes do Bubble, sem links quebrados.

### Rationale
- Alinha latência p95 < 150ms no backend (projeção local + Caffeine + `304`) com cumprimento estrito da cadência gratuita de 30 minutos e transição instantânea na abertura dos pregões.
- Isola falhas de rede por mercado e protege 100% da superfície contra SSRF, race conditions e vazamento de detalhes internos.

### Alternatives Considered
- *Consultar APIs externas sob demanda na requisição do usuário*: **Rejeitado** — estoura cota gratuita em minutos, viola `SC-002` (< 2s) e acopla disponibilidade da UI a provedores externos.
- *`Cache-Control: max-age=1800` sem revalidação*: **Rejeitado** — atrasaria a transição de `PRE_MARKET` para `OPEN` (`FR-011`) em até 30 minutos no navegador do usuário.
