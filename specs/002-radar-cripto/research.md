# Pesquisa Técnica (Fase 0): Radar Cripto — Triagem Técnica Multi-Indicadores

**Feature**: `002-radar-cripto`  
**Módulo Spring Modulith**: `com.cryptostocks.radar`  
**Data**: `2026-11-26`  
**Status**: Completo — Todos os pontos técnicos e de arquitetura resolvidos (zero pendências em aberto)

Este documento consolida todas as decisões técnicas de Fase 0 para o módulo **Radar Cripto (`002`)**, alinhadas integralmente à Constituição da Plataforma (`v1.0.0`, Princípios I–VI e Portões `G1–G8`), ao blueprint tecnológico canônico de 2026 (`Java 25 LTS`, `Spring Boot 4.1.3`, `Spring Modulith 2.1.2`, `PostgreSQL 18 + TimescaleDB 2.31.2`, `React 19.3.1 + TypeScript 7.0.2 + Vite 8.4.0 + Tailwind 4.3.5`) e às 4 clarificações aprovadas na Sessão 2026-11-26 de `spec.md`.

---

## 1. Fontes 100% Gratuitas, Arquitetura de Ingestão e Orçamento de Cotas

### Decisão
Adotar arquitetura de **ingestão centralizada em `radar`** (eliminando qualquer chamada duplicada por `001`, `003`, `005` e `006`) apoiada em **fontes públicas 100% gratuitas**, combinando:
1. **Binance Public Data API** (`https://data-api.binance.vision/api/v3`, sem chave de API, limite `6.000 weight/min/IP`, teto operacional interno rígido em `4.500 weight/min` monitorado via cabeçalho `X-MBX-USED-WEIGHT-1M`) para cotações spot 24h (`ticker/24hr`) e candles OHLCV (`klines`) das criptomoedas listadas do Top 250.
2. **CoinGecko Demo API** (`https://api.coingecko.com/api/v3`, chave gratuita opcional via `COINGECKO_API_KEY` em header `x-cg-demo-api-key`, limite `100 req/min` e `10.000 créditos/mês`) para descoberta canônica do universo **Top 250 por capitalização de mercado** (incluindo stablecoins), `Rank`, dominância global do Bitcoin (`/global`) e fallback de cotações/OHLC para tokens fora da Binance.
3. **Alternative.me Fear & Greed API** (`https://api.alternative.me/fng/?limit=30`, sem chave, atribuição exibida) para **Sentimento Diário do Bitcoin**.
4. **Yahoo Finance v8** (`DX-Y.NYB` e `GC=F`, sem chave, sessão cookie+crumb em cache) com fallbacks 100% gratuitos sem chave (**Binance `PAXGUSDT`** 24/7 para Ouro e **FRED CSV `DTWEXBGS`** + **AwesomeAPI `USD-BRL`/`EUR-USD`** para Índice/Tendência do Dólar USD) para o cabeçalho macro de 15 minutos.

### Prova Matemática de Orçamento de Cotas (Operação Contínua 24/7)

#### A. Binance Public Data (`6.000 weight/min` disponíveis)

| Operação | Endpoint | Peso/Chamada | Cadência Escalonada | Consumo Médio (`weight/min`) | % do Limite (`6.000`) |
|---|---|---:|---|---:|---:|
| Cotações spot Top 250 + barra em formação | `GET /api/v3/ticker/24hr` (todos os pares) | 40 | A cada `60s` (reusado por `001`, `002`, `005`) | `40,0` | `0,67%` |
| Reconciliação OHLCV `1h` (`limit=5`) | `GET /api/v3/klines` (~220 pares Binance) | 2 | Escalonado a cada `15 min` (~14,7 pares/min) | `29,3` | `0,49%` |
| Reconciliação OHLCV `4h` (`limit=3`) | `GET /api/v3/klines` (~220 pares Binance) | 2 | Escalonado a cada `15 min` (~14,7 pares/min) | `29,3` | `0,49%` |
| Reconciliação OHLCV `1d` (`limit=3`) | `GET /api/v3/klines` (~220 pares Binance) | 2 | Escalonado a cada `30 min` (~7,3 pares/min) | `14,7` | `0,25%` |
| Reconciliação OHLCV `1w` (`limit=2`) | `GET /api/v3/klines` (~220 pares Binance) | 2 | Escalonado a cada `60 min` (~3,7 pares/min) | `7,3` | `0,12%` |
| Gráfico inline `30m` sob demanda (`limit=150`) | `GET /api/v3/klines` (cache Caffeine 5 min) | 2 | Sob demanda (~5 cache misses/min pico) | `<= 10,0` | `0,17%` |
| **Total em Regime Permanente** | — | — | **Indicadores frescos a cada 5 min** | **`120,6 – 130,6 wt/min`** | **`2,01% – 2,18% (< 3%)`** |

- **Como obtemos indicadores frescos a cada 5 minutos consumindo apenas ~2,1% da cota Binance?**
  Um candle fechado de `1h`, `4h`, `1d` ou `1w` só se altera no fechamento do respectivo intervalo; durante a barra em aberto, apenas o candle em formação (`high`, `low`, `close`, `volume`) evolui. A cada ciclo de **5 minutos**, o `radar` combina os candles fechados persistidos em `rd_ohlcv_candle` (reconciliados em lotes escalonados com `klines`) com o preço/volume em tempo real da coleta de 60s de `ticker/24hr`, atualizando o candle em formação e recalculando todos os indicadores técnicos em memória para os Top 250 ativos. Na virada exata de hora/4h/dia/semana UTC, o reconciliador grava o candle fechado autoritativo da exchange.
- **Carga inicial (*cold-start backfill*)**: executada uma única vez na inicialização de banco vazio, limitada por Resilience4j `RateLimiter` a `15 req/s` (`30 wt/s = 1.800 wt/min`, 30% do limite), carregando `1h` (200 barras), `4h` (200 barras), `1d` (400 barras — cobre `1 Ano`, `120d`, `EMA 100` e `10d` Volume de Atenção) e `1w` (60 barras — cobre `RSI Semanal + Média RSI Semanal + Supertrend Semanal`) em ~60–90 segundos sem risco de HTTP `429`/`418`.

#### B. CoinGecko Demo API (`10.000 req/mês` — Orçamento Consolidado da Plataforma)

| Operação | Endpoint | Cadência | Requisições/Mês | % da Cota (`10.000`) | Módulo Consumidor |
|---|---|---|---:|---:|---|
| Universo Top 250 + Rank + Market Cap + Fallback preços | `GET /api/v3/coins/markets?vs_currency=usd&order=market_cap_desc&per_page=250&page=1` | A cada `15 min` | `2.880` | `28,8%` | `002 radar` (reusado por `001`, `003`, `005`, `006`) |
| Dominância do Bitcoin (`%`) | `GET /api/v3/global` | A cada `15 min` | `2.880` | `28,8%` | `002 radar` (Cabeçalho Macro) |
| Fallback OHLC/cotações para tokens Top 250 fora da Binance & novos listados | `GET /api/v3/coins/{id}/ohlc` (teto interno `2 req/h` / `48 req/dia`) | Escalonado sob demanda | `1.440` | `14,4%` | `002 radar` |
| **Subtotal `002 radar`** | — | — | **`7.200`** | **`72,0%`** | `002 radar` (fonte central cripto) |
| Tendências Sociais (`007 platform` — cadência reduzida para `60 min`) | `GET /api/v3/search/trending` | A cada `60 min` | `720` | `7,2%` | `007 platform` |
| **Total Plataforma Nominal (Modo Demo Key)** | — | — | **`7.920 / 10.000`** | **`79,2% < 80%`** | **Folga (*headroom*) de `2.080 req/mês` (`20,8%`)** |

- **Guardrail de Retentativas & Backoff Adaptativo (consumo real `< 80%` incluindo retries)**: o adaptador `CoinGeckoDemoAdapter` aplica teto rígido de retentativas Resilience4j (`maxAttempts = 2` somente em erros transitórios idempotentes `IOException`/`502`/`503`/`504`, abertura imediata de `CircuitBreaker` em HTTP `429` respeitando integralmente `Retry-After`) combinado a **backoff adaptativo por cota mensal** (quando o contador mensal projetado atinge `75%`, a cadência de `/coins/markets` e `/global` recua automaticamente para `20–30 min` e o fallback OHLC opcional é suspenso), garantindo que o consumo efetivo — mesmo incluindo retentativas — permaneça com segurança **`< 80%`** da cota de `10.000 req/mês`.
- **Modo sem chave (*keyless fallback*)**: se `COINGECKO_API_KEY` não estiver definida no ambiente, o scheduler do CoinGecko reduz automaticamente a cadência de `/coins/markets` e `/global` para `30 min` (`1.440 + 1.440 = 2.880 req/mês`), suspende o fallback OHLC opcional, respeita `Retry-After` e preserva o último `Rank` válido em `rd_asset`.

#### C. Indicadores Macro (Cadência de 15 minutos — `FR-001` e `FR-002`)

| Indicador Macro | Fonte Primária | Cadência | Consumo | Fallback Gratuito Automático | Classificação Determinística |
|---|---|---|---|---|---|
| **Sentimento Diário do Bitcoin** | Alternative.me `GET /fng/?limit=30` | Poll 60m / serve 15m | `720 req/mês` | Último valor válido em `rd_macro_indicator` (`STALE`) | `0–24` Medo Extremo; `25–44` Medo; `45–54` Neutro; `55–74` Ganância; `75–100` Ganância Extrema |
| **Dominância do Bitcoin (%)** | CoinGecko `GET /api/v3/global` | 15 min | Incluso nos `72,0%` de `002` (`79,2%` total plataforma) | Razão `BTC mcap / soma(Top 250 mcap)` marcada `STALE` | Percentual `NUMERIC(8,4)` + variação 24h |
| **Tendência do Dólar (USD)** | Yahoo Finance v8 `DX-Y.NYB` | 15 min | `4 req/h` | FRED CSV `DTWEXBGS` (sem chave) → AwesomeAPI `USD-BRL`/`EUR-USD` | Escala de 5 níveis (`Alta Forte` .. `Baixa Forte`) via EMA 9/21/50 + RSI-14 |
| **Tendência do Ouro** | Yahoo Finance v8 `GC=F` | 15 min | `4 req/h` | **Binance `PAXGUSDT`** (ouro físico tokenizado 24/7, ativo inclusive em fins de semana!) | Escala de 5 níveis (`Alta Forte` .. `Baixa Forte`) via EMA 9/21/50 + RSI-14 |

### Justificativa
Garante operação sustentável 100% gratuita 24/7 com consumo `< 3%` na Binance e orçamento consolidado CoinGecko Demo da plataforma em **`7.920 / 10.000 req/mês` (`79,2% < 80%`)** — composto por `7.200 req/mês` (`72,0%`) de `002 radar` e `720 req/mês` (`7,2%`) de `007 platform` (`/api/v3/search/trending` em cadência de `60 min`), deixando `2.080 req/mês` (`20,8%`) de folga sob teto de retentativas Resilience4j + backoff adaptativo — elimina chamadas duplicadas nos módulos `001`/`003`/`005`/`006` (Princípio IV / Gate G5) e previne bloqueios de fim de semana no indicador de Ouro usando `PAXGUSDT` como fallback contínuo.

### Alternativas Consideradas
- *CoinMarketCap / Messari / CryptoCompare pagos ou freemium restritos*: Rejeitados — exigem assinatura paga ou foram descontinuados em planos gratuitos em 2026.
- *Polling de `klines` `1h` para todos os 250 ativos a cada 1 min*: Rejeitado — geraria 500 weight/min desnecessários e maior latência de I/O quando `ticker/24hr` já entrega atualizações de preço em 1 única requisição de peso 40.

---

## 2. Motor Determinístico de Indicadores Técnicos: Ta4j `0.29.0` (`DecimalNum`) + `BigDecimal` Puro

### Decisão
Separar rigorosamente o motor técnico em duas fronteiras alinhadas à Arquitetura Hexagonal (Princípio I) e à proibição absoluta de `double`/`float` (Princípio II):
1. **Camada `radar/domain` (100% Java 25 puro — ZERO imports externos fora de `java.*`)**: concentra todas as regras de negócio determinísticas da especificação em `BigDecimal` com `MathContext(20, RoundingMode.HALF_EVEN)` (e `RoundingMode.HALF_UP` exclusivamente em políticas de formatação de exibição):
   - Classificador de zonas de `RSI`, cálculo de `Estocástico Rápido` vs. `Estocástico Lento`, regra de empate de direção do `Supertrend`, detecção de `Volume de Atenção (>= 2×)`, classificação `MACD / MACD Signal`, posicionamento `Bollinger`, matriz de alinhamento `SMA`/`EMA` e `EMA 12 x EMA 50`, `BTC x ALT`, `Performance`, matriz multi-horizonte de `Tendências` + transições, **Pivot Points Clássicos diários (`S1–S3`, `R1–R3`)**, política de precisão decimal adaptativa (`>= $1,00` vs `< $1,00`) e validador de filtros encadeados.
2. **Adaptador `radar/adapter/out/indicator/Ta4jDecimalIndicatorAdapter` (atrás da porta `TechnicalSeriesPort`)**: encapsula `org.ta4j:ta4j-core:0.29.0` configurado **obrigatoriamente** com `DecimalNumFactory.getInstance(new MathContext(20, RoundingMode.HALF_EVEN))` (proibido `DoubleNum` por teste ArchUnit!) para séries suavizadas clássicas (`RSIIndicator(14)`, `SMAIndicator`, `EMAIndicator`, `MACDIndicator(12,26)`, `BollingerBands*(20, 2.0σ)`, `ATRIndicator(10)` e cálculo das bandas base do `SuperTrendIndicator(10, 3.0)`).

### Especificação Determinística das 11 Visões Técnicas

| # | Visão | Fórmula / Parâmetros Exatos (`BigDecimal`, `MathContext(20, HALF_EVEN)`) | Histórico Mínimo (senão `—`) | Regra de Fronteira / Edge Case |
|---|---|---|---|---|
| 1 | **`BTC x ALT`** (`FR-012`) | Retorno relativo composto contra BTC: `((1 + r_alt) / (1 + r_btc) - 1) × 100` em `1h`, `1d`, `7d`, `30d`, `120d` (usando `close_t` vs `close_{t-k}`). | `1h`: 2 barras `1h`; `1d`: 2 `1d`; `7d`: 8 `1d`; `30d`: 31 `1d`; `120d`: 121 `1d` | Para o próprio `BTC`, retorno relativo = `0.0000%`. Se `1 + r_btc <= 0`, retorna `NULL` (`—`). |
| 2 | **`Performance`** (`FR-013`) | Retorno percentual `((close_t - close_{t-k}) / close_{t-k}) × 100` em `Dia (1d)`, `Semana (7d)`, `Mês (30d)`, `3 Meses (90d)`, `6 Meses (180d)`, `1 Ano (365d)` + coluna `Tendência de Curto Prazo`. | `2`, `8`, `31`, `91`, `181`, `366` candles `1d` respectivamente | Ativos recém-listados exibem `—` apenas nas janelas sem histórico; `close_{t-k} <= 0` → `NULL`. |
| 3 | **`Tendências`** (`FR-014`, `FR-015`) | Escore composto determinístico `[-4, +4]` por horizonte mapeado em `ALTA_FORTE (>= +3)`, `ALTA (+1..+2)`, `NEUTRA (0)`, `BAIXA (-2..-1)`, `BAIXA_FORTE (<= -3)`:<br>• **Curto `1h` (`trend_1h` para `003`)**: EMA 9 vs 26 (`1h`), EMA 12 vs 50 (`1h`), Supertrend (`1h`) e RSI `1h` (`>55`/`<45`).<br>• **Curto (`trend_short_term`)**: EMA 9 vs 26 (`1h`/`4h`), EMA 12 vs 50 (`4h`), Supertrend (`4h`), RSI `4h` (`>55`/`<45`).<br>• **Médio**: EMA 12 vs 50 (`4h`/`1d`), Supertrend (`1d`), MACD (`1d`), RSI `1d` (`>55`/`<45`).<br>• **Longo**: EMA 9 vs 100 (`1d`), Supertrend (`1w`), RSI `1w` (`>55`/`<45`), Performance `3m`.<br>• **Transição**: compara estado atual vs. último estado distinto em `rd_indicator_history` (janelas 24h / 7d / 30d) gerando `PREV → CURR` ou `STABLE_<STATE>`. | `1h`: 50 `1h`; Curto: 50 `1h` + 50 `4h`; Médio: 50 `1d`; Longo: 100 `1d` + 15 `1w` | Divergência entre horizontes (ex.: Curto `Alta Forte` e Longo `Baixa Forte`) é preservada integralmente sem suavização artificial. |
| 4 | **`RSI`** (`FR-016`, `FR-017`) | Wilder `RSI(14)` + `SMA(14)` sobre a série RSI em `1h`, `4h`, `1d`, `1w` (8 colunas numéricas). | `RSI`: `>= 15` barras; `Média RSI`: `>= 28` barras no timeframe | Limiares exatos: `RSI < 30` → **`SOBREVENDIDO` (vermelho)**; `30 <= RSI <= 70` (inclusive `30.0000` e `70.0000`) → **`NEUTRO` (cinza)**; `RSI > 70` → **`SOBRECOMPRADO` (verde)**. |
| 5 | **`Estocástico (Stoch)`** (`FR-018`) | Base diária: **Rápido** `%K(14,1) = ((C - L14) / (H14 - L14)) × 100` (suavização 1); **Lento** `%K(14,3) = SMA3(%K_fast)`. | Rápido: `>= 14` barras `1d`; Lento: `>= 16` barras `1d` | Se `H14 == L14`, valor = `50.0000` (sem divisão por zero). Status independentes: `< 20` `SOBREVENDIDO`, `20 <= x <= 80` `NEUTRO`, `> 80` `SOBRECOMPRADO`. |
| 6 | **`Supertrend`** (`FR-019`) | `ATR(10)`, multiplicador `3.0` em `1h`, `4h`, `1d`, `1w`. Expõe `flipPrice` (`NUMERIC(20,8)` = banda inferior final em alta ou banda superior final em baixa) e direção. | `>= 11` barras por timeframe | Regra determinística estrita: `price > flipPrice → ALTA`; `price < flipPrice → BAIXA`; **`price.compareTo(flipPrice) == 0` → mantém direção imediatamente anterior** (persistida em `rd_indicator_history` / snapshot anterior). |
| 7 | **`Volume de Atenção`** (`FR-020`) | `dailySignedChangePct = ((close_t - close_{t-1}) / close_{t-1}) × 100`; `absToday = |dailySignedChangePct|`; `avg10d = mean(|dailySignedChangePct_{t-10..t-1}|)`; `ratio = absToday / avg10d`. | `>= 12` barras diárias (`close_{t-11}..close_t`: 10 retornos anteriores + barra atual) | Dispara quando `avg10d > 0` e **`ratio >= 2.0000`**; direção `POSITIVO` (`> 0`) ou `NEGATIVO` (`< 0`). Sem rótulo de compra/venda. |
| 8 | **`MACD / MACD Signal`** (`FR-021`) | Base diária: `MACD = EMA(12) - EMA(26)`, `Signal = EMA(9, MACD)`, `Histogram = MACD - Signal`. | `>= 35` barras `1d` | `MACD > Signal → POSITIVO`; `MACD < Signal → NEGATIVO`; empate mantém status anterior (padrão inicial `NEGATIVO`). **Stablecoins (`USDT`, `USDC`, `PYUSD`) são explicitamente preservadas** (`is_stablecoin = true`) como heurística *risk-off*. |
| 9 | **`Bollinger`** (`FR-022`) | Base diária: `Middle = SMA(20)`, `Upper = Middle + 2.0 × σ20`, `Lower = Middle - 2.0 × σ20`. | `>= 20` barras `1d` | `upperCross`: `ACIMA` se `price > Upper`, senão `ABAIXO`. `lowerCross`: `ACIMA` se `price >= Lower`, senão `ABAIXO`. Dentro das bandas = `(ABAIXO, ACIMA)`. Modal inline ativa overlay `BOLLINGER` automaticamente. |
| 10 | **`SMA / EMA`** (`FR-023`, `FR-024`) | Alternância `SMA` / `EMA` em base diária: rápida `9` vs `12`, `26`, `50`, `100` (`ACIMA` se `MA9 > MAn`, `ABAIXO` se `MA9 <= MAn`). Matriz multi-timeframe `EMA 12 x EMA 50` em `1h`, `4h`, `1d`. | `>= N` barras no timeframe (`12`, `26`, `50`, `100`) | Colunas sem histórico exibem `—` isoladamente (ex.: ativo com 60 dias mostra `9x12`, `9x26`, `9x50`, e `—` apenas em `9x100`). Postura estritamente heurística. |
| 11 | **`Suportes e Resistências`** (`FR-025`) | **Pivot Points Clássicos (base diária anterior `H, L, C`)**:<br>`PP = (H + L + C) / 3`<br>`R1 = 2·PP - L` \| `S1 = 2·PP - H`<br>`R2 = PP + (H - L)` \| `S2 = PP - (H - L)`<br>`R3 = H + 2·(PP - L)` \| `S3 = L - 2·(H - PP)` | `>= 1` barra diária UTC fechada | Invariante matemática garantida para todo candle válido (`L <= C <= H`): **`S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3`**. Cópia em 1 clique por nível no frontend. |

### Tratamento Explícito de Stablecoins (`USDT`, `USDC`, `PYUSD`)
Como a Binance utiliza `USDT` como moeda de cotação principal, o par `USDTUSDT` não existe. Para cumprir integralmente `FR-021` sem excluir ou deixar stablecoins sem métricas:
- `USDC` é ingerido diretamente via par Binance `USDCUSDT` (além de CoinGecko).
- `USDT`, `PYUSD` e demais stablecoins presentes no Top 250 acumulam candles sintéticos `1h`/`4h`/`1d`/`1w` em USD a partir das leituras de `15 min` já coletadas do CoinGecko `/coins/markets` (zero créditos adicionais!), capturando prêmios de fuga para liquidez (*flight-to-safety*, ex.: `$1.0004–$1.0012`) que tornam seu `MACD` genuinamente `Positivo` em quedas severas do mercado cripto.
- Na tela `BTC x ALT`, stablecoins utilizam `r_alt` em USD frente a `r_btc`, evidenciando imediatamente sua força relativa positiva durante quedas do Bitcoin.

### Precisão Decimal Adaptativa (`FR-026`)
Para preços unitários, `Supertrend` (`flipPrice`) e `Suportes e Resistências` (`S1–S3`, `R1–R3`):
- Persistência canônica em banco: sempre `NUMERIC(20,8)` em `USD`; serialização JSON via Jackson 3 com `StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN` (nunca notação científica como `1.25E-6`).
- Regra determinística de `decimalPlaces` calculada no domínio:
  - Se `valor >= 1000.00`: `2` casas decimais.
  - Se `1.00 <= valor < 1000.00`: mínimo `2` casas (expandido para `3–4` se níveis adjacentes `S1–S3`/`R1–R3` colidirem em 2 casas).
  - Se `valor < 1.00`: calcula o menor número de casas decimais entre `4` e `8` que preserve pelo menos `4` algarismos significativos após os zeros à esquerda **e** garanta distinção entre `S1, S2, S3, R1, R2, R3` (limitado ao teto de `8` casas decimais).

### Justificativa
Isolar `Ta4j` no adaptador de saída com `DecimalNum` mantém `radar/domain` 100% puro para ArchUnit, elimina erros de ponto flutuante binário em memecoins/microcaps e garante 100% de fidelidade às 11 visões técnicas.

### Alternativas Consideradas
- *Usar `DoubleNum` no Ta4j*: Rejeitado — viola Princípio II (NON-NEGOTIABLE) e colapsa níveis de Pivot Points em tokens `< $0,0001`.
- *Importar `ta4j-core` diretamente em `radar/domain`*: Rejeitado — manter o domínio livre de bibliotecas externas protege a pureza hexagonal de longo prazo e simplifica testes unitários puros.
- *Calcular indicadores sob demanda na requisição HTTP*: Rejeitado — violaria `SC-007` (`< 2s` para Top 250) e sobrecarregaria CPU/DB em cada ordenação/filtro.

---

## 3. Motor de Filtros Encadeados (`filtro do filtro`) à Prova de SQL Injection

### Decisão
Adotar um **AST tipado com whitelist estrita por visão** exposto via `POST /api/v1/radar/{view}/query` (classificado no *Read Tier* de `120 req/min` do Bucket4j), com validação em três camadas:
1. **Camada HTTP (`@Valid`)**: `RadarQueryRequest` (`record` imutável) limita `conditions.size() <= 20`, `page >= 0`, `size` em `1..250`, `search` com `@Size(max = 40)` e `@Pattern(regexp = "^[\\p{L}\\p{N}\\s._-]*$")`.
2. **Camada de Domínio (`RadarFilterFieldRegistry`)**: cada uma das 11 visões possui um `enum` fechado (`sealed interface RadarFilterField`) mapeando cada token da API para:
   - Tipo (`NUMERIC`, `ENUM`, `BOOLEAN`);
   - Operadores permitidos (`EQ`, `GT`, `GTE`, `LT`, `LTE` para `NUMERIC`; `EQ`, `IN` para `ENUM`; `EQ` para `BOOLEAN`);
   - Conjunto fechado de valores válidos (para `ENUM`);
   - Identificador interno estático da coluna (jamais concatenado a partir de texto do usuário).
   - Qualquer campo desconhecido, operador incompatível com o tipo, campo pertencente a outra visão ou payload suspeito (ex.: `"rsi4h; DROP TABLE rd_asset_snapshot--"`) é rejeitado imediatamente com HTTP `422` RFC 9457 (`VALIDATION_ERROR`).
3. **Camada de Persistência (`adapter/out/persistence`)**: construção exclusiva via **JPA Criteria API / Spring Data `Specification`** 100% parametrizada (bind variables `?`), com ordenação `NULLS LAST` explícita (`CASE WHEN col IS NULL THEN 1 ELSE 0 END ASC, col ASC/DESC, market_cap_rank ASC`) garantindo que registros com `—` apareçam sempre ao final tanto em ordem ascendente quanto descendente (`FR-006`).
- **Condições contraditórias em `002` (US1 Cenário 4)**: combinações sintaticamente válidas porém mutuamente excludentes (ex.: `btcRel1d >= 10` E `btcRel1d < 0`) **NÃO** retornam erro HTTP; retornam `200 OK` com `items: []`, `totalElements: 0`, `emptyReason: "NO_MATCHING_ASSETS"` e `contradictoryFiltersDetected: true` para que o frontend exiba o estado vazio informativo preservando os filtros para edição e o botão **Limpar** em 1 clique.
- **Moeda não-USD em filtros de preço (`USD` padrão, `BRL`, `EUR`)**: quando o usuário filtra uma coluna monetária (`currentPrice`, `supertrend*FlipPrice`, `support1..3`, `resistance1..3`) usando `BRL` ou `EUR`, o serviço converte o limiar informado para `USD` usando a mesma taxa de câmbio determinística (`FxRatePort`) aplicada na projeção da resposta, garantindo consistência exata entre o valor exibido e o predicado filtrado.

### Justificativa
Elimina estruturalmente qualquer vetor de SQL Injection em filtros dinâmicos e `ORDER BY` (Gate G4 / OWASP ASVS L2), mantém latência `< 20 ms` sobre os 250 registros indexados + cache Caffeine L1, e cumpre exatamente o comportamento de estado vazio da especificação.

### Alternativas Consideradas
- *Passar filtros encadeados em query string `GET` (`?filter=rsi4h:gte:45&filter=...`)*: Rejeitado — frágil para múltiplos filtros encadeados, difícil de tipar em OpenAPI 3.1 e suscetível a truncamento/logging excessivo de URLs.
- *SQL nativo com interpolação de nome de coluna*: Proibido — viola Princípio III / Gate G4.

---

## 4. Resiliência, *Stale-While-Revalidate* e Cache em Camadas

### Decisão
1. **Resilience4j `2.4.0`** aplicado programaticamente em cada adaptador de saída em `radar/adapter/out/marketdata` (com instâncias isoladas por provedor: `binance`, `coingecko`, `alternativeme`, `yahoo-macro`, `fred-macro`):
   - `CircuitBreaker`: `slidingWindowSize=10`, `failureRateThreshold=50%`, `waitDurationInOpenState=60s` (Binance/Yahoo) / `120s` (CoinGecko).
   - `TimeLimiter`: `10s` leitura / `5s` conexão (`HttpClient.Redirect.NEVER` via `SafeHttpClientPort` com allowlist estrita de hosts anti-SSRF).
   - `Retry`: máximo `2` tentativas apenas para falhas transitórias idempotentes (`IOException`, `502`/`503`/`504`) com *exponential backoff + jitter*; para HTTP `429`, **respeita integralmente `Retry-After`** e abre curto circuito de proteção sem tempestade de retentativas.
   - `RateLimiter` / `Bulkhead`: limita concorrência de saída a 4 threads virtuais simultâneas por provedor.
2. ***Stale-While-Revalidate* na Persistência e Cache**:
   - Se um provedor falhar ou sofrer rate limit durante um ciclo de 5 min (tabelas) ou 15 min (macro), o último snapshot válido em `rd_asset_snapshot` / `rd_macro_indicator` **nunca é apagado**; o registro recebe `data_status = 'STALE'` mantendo o `as_of` original da última atualização bem-sucedida.
   - Na falha parcial de 1 dos 4 indicadores macro (`FR-002`), apenas aquela linha marca `STALE` (ou `UNAVAILABLE` se nunca houve leitura prévia), mantendo os outros 3 indicadores e todas as 11 tabelas 100% operacionais.
3. **Cache L1 Caffeine (`3.3.1`) via Spring Cache (pronto para Redis L2)**:
   - Namespaces com chaves serializáveis: `radar:macro` (TTL 2 min, max 10), `radar:query` (TTL 60s, max 500), `radar:inline-chart` (TTL 5 min, max 250), `radar:quotes` (TTL 60s, max 10).
   - Invalidação determinística orientada a eventos: conclusão de ciclo (`RadarCycleCompletedEvent`) invalida `radar:query` e `radar:quotes`; atualização macro invalida `radar:macro`; `FavoriteToggledEvent` invalida entradas de consulta com `favoritesOnly=true` do respectivo `ownerId`.

### Justificativa
Cumpre `SC-007` (`< 2s` em 95% das interações), `SC-008` (operação contínua em falhas parciais), `FR-002` e `FR-009`, além de estar 100% pronto para ativação do perfil `redis` na escala horizontal (Princípio II / Gate G2 e G5).

### Alternativas Consideradas
- *Retornar HTTP `503` quando Binance ou CoinGecko sofrerem throttling momentâneo*: Rejeitado — quebraria a experiência de triagem e violaria `FR-002`, `FR-009` e Princípio IV.

---

## 5. Integração Inter-Módulos e Unificação de Favoritos (`001`, `003`, `005`, `006`, `shared`)

### Decisão
Respeitar isolamento estrito de módulos Spring Modulith (Princípio I / Gate G1 — zero `JOIN`s ou FKs SQL entre módulos):
- **Favoritos Unificados de Cripto (`FR-007`)**: `radar` **não** cria tabela própria de favoritos. O módulo expõe endpoints finos `/api/v1/radar/favorites` (`GET`, `PUT /{symbol}`, `DELETE /{symbol}`) que validam o ticker, resolvem `OwnerId` via `OwnerContextPort` (`shared`) e delegam 100% para a porta pública unificada `FavoritePort` residente no módulo aberto `com.cryptostocks.shared` (persistida em `sh_user_favorites` com `owner_id UUID NOT NULL` + PostgreSQL `FORCE ROW LEVEL SECURITY` e compartilhada com `001 portfolio`, evitando dependência cíclica `portfolio <-> radar` no grafo Spring Modulith!). Qualquer alteração no Radar ou no Portfólio reflete instantaneamente em ambos, sem duplicação de fonte de verdade.
- **Publicação de Ciclo (`003 monitor`)**: ao concluir cada ciclo de 5 minutos, `radar` publica `RadarCycleCompletedEvent` no **Spring Modulith Event Publication Registry** (transactional outbox), acordando `003 monitor` para avaliar alertas pré-configurados e personalizados usando `RadarSnapshotQueryPort` — **0 chamadas externas extras**.
- **Reuso de Dados de Mercado (`001`, `005`, `006`)**: `radar` expõe `CryptoMarketDataPort` e `RadarSnapshotQueryPort` em `com.cryptostocks.radar.api`, fornecendo cotações 60s (`001`), snapshots Top 250 (`005` Bubble) e séries OHLCV diárias persistidas em `rd_ohlcv_candle` (`006` lote diário 07:00).

### Justificativa
Garante fonte única de verdade para Top 250 Cripto e Favoritos, zero acoplamento de schema entre módulos e conformidade verificável por `ApplicationModules.of(CryptoStocksApplication.class).verify()`.

---

## 6. Frontend Reativo, Gráfico Inline (Lightweight Charts `5.3.0`) e Preservação de Contexto

### Decisão
Implementar `frontend/src/features/radar/` com **React `19.3.1`**, **TypeScript `7.0.2` (`strict: true`)**, **Vite `8.4.0`**, **Tailwind CSS `4.3.5`**, **TanStack Table `8.21.3`**, **TanStack Query `5.108.4`** e **TradingView Lightweight Charts `5.3.0`**:
- **API v5 obrigatória do Lightweight Charts**: utilizar exclusivamente `chart.addSeries(CandlestickSeries, opts)` (Pane 0: preço + overlays opcionais `LineSeries` para Bandas de Bollinger quando originado da tela `Bollinger`), `chart.addSeries(HistogramSeries, opts, 1)` (Pane 1: Volume) e `chart.addSeries(LineSeries, opts, 2)` (Pane 2: RSI-14 + Média RSI-14 com linhas horizontais `30` e `70`). Proibido usar `addCandlestickSeries` (removido na v5).
- **Cancelamento de requisições concorrentes**: todas as queries passam `signal` do TanStack Query (`AbortController`) ao cliente HTTP tipado, descartando respostas obsoletas em trocas rápidas de visão, filtros ou timeframes no modal inline (Princípio V).
- **Preservação integral de contexto (`FR-008`, `FR-011`, `SC-002`)**:
  - Estado global do módulo Radar (preservado ao trocar entre as 11 visões): cabeçalho macro e toggle `favoritesOnly`.
  - Estado local por visão (`viewKey`): `conditions[]`, `sort`, `page`, `pageSize`, `maType` (para `SMA / EMA`). Ao trocar de visão, filtros incompatíveis de outra visão nunca vazam nem causam erro (`FR-008`).
  - O `InlineChartModal` monta como camada sobreposta (`Portal` com captura de tecla `ESC`), mantendo a instância da tabela montada abaixo — fechar o modal retorna instantaneamente à mesma página, posição de rolagem, ordenação e filtros ativos (`SC-002`).
- **Segurança & Postura Não-Consultiva (`FR-027`, Gate G6 e G8)**: zero `dangerouslySetInnerHTML`, rótulos textuais acompanhando todas as cores de crachás (acessibilidade), botão copiar com feedback tátil/visual nos 6 níveis de `Suportes e Resistências` e banner persistente `NonAdvisoryNotice` em todas as 11 telas e no modal inline.

### Alternativas Consideradas
- *Desmontar a tabela ao abrir o gráfico em rota separada*: Rejeitado — exige serializar scroll/página/filtros complexos na URL e aumenta risco de perda de contexto (`SC-002`).
- *Recharts / ECharts para o gráfico inline*: Rejeitado — inferior em ergonomia financeira multi-pane (zoom, crosshair sincronizado e overlays de Bollinger) frente ao Lightweight Charts `5.3.0`.
