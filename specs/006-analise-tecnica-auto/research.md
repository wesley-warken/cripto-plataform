# Pesquisa Técnica e Decisões Arquiteturais (Fase 0): Análise Técnica Diária Automatizada (`006-analise-tecnica-auto`)

**Feature**: `006-analise-tecnica-auto`  
**Módulo Spring Modulith**: `com.cryptostocks.technicalanalysis`  
**Data**: `2026-11-26`  
**Status**: Fase 0 concluída — todas as decisões técnicas resolvidas e consolidadas

---

## 1. Motor Determinístico Diário das 07:00 BRT em `BigDecimal` (Zero `double`/`float`)

### 1.1 Decisão
Implementar o motor analítico diário integralmente na camada `domain` em **Java 25 puro** utilizando exclusivamente **`BigDecimal`** com `MathContext(20, RoundingMode.HALF_EVEN)` como padrão de cálculo interno (e `RoundingMode.HALF_UP` exclusivamente no arredondamento de apresentação de probabilidades percentuais) para `SMA(20)`, `SMA(50)`, pivôs fractais, regressão linear e geometria — com **zero dependências externas (`org.ta4j`, Spring, JPA, HTTP, Jackson) e proibição absoluta de `DoubleNum`, `double`, `float`, `Double` e `Float`**.

O motor executa em 5 estágios determinísticos sequenciais por ativo sobre a série diária (`1d`, últimos 180 pregões/dias fechados) já armazenada localmente pelos módulos proprietários (`002 radar` e `004 stocks`):

1. **Classificação de Sentimento (`SMA 20` vs `SMA 50` + fechamento + inclinação)**:
   - Calcula `SMA(20)` e `SMA(50)` em `BigDecimal` sobre os preços de fechamento (`close`) diários e a inclinação de 5 períodos da `SMA(20)` (`slope5 = SMA20[t] - SMA20[t-5]`).
   - **`BULLISH`**: `close > SMA(20)` **E** `SMA(20) > SMA(50)` **E** `slope5 >= 0`.
   - **`BEARISH`**: `close < SMA(20)` **E** `SMA(20) < SMA(50)` **E** `slope5 <= 0`.
   - **`NEUTRO`**: qualquer divergência entre fechamento, ordem relativa `SMA(20)`/`SMA(50)` ou inclinação; também aplicado quando o ativo possui histórico inferior a 50 candles diários.
   - **Fundamento textual determinístico (`sentiment_rationale`)**: gerado na mesma passada em PT-BR ancorado nos valores exatos calculados (ex.: para `Neutro`, *"As médias móveis de 20 e 50 períodos não concordam em uma direção definida em relação ao fechamento atual ($X)"*).

2. **Detecção de Pivôs / Swings Fractais (`N = 5`) e `Regiões Importantes`**:
   - Identifica *Swing Highs* (`high[i] == max(high[i-5..i+5])`) e *Swing Lows* (`low[i] == min(low[i-5..i+5])`) sobre a janela dos últimos 120 candles diários (excluindo as 5 barras mais recentes apenas da confirmação fractal para evitar *look-ahead bias*).
   - Agrupa níveis próximos em clusters horizontais usando tolerância relativa de **`±1.5%`** (`|p1 - p2| / p1 <= 0.015` em `BigDecimal`), calculando o preço representativo ponderado por quantidade de toques e recência.
   - Classifica cada cluster relativo ao último fechamento: abaixo do preço atual = **`SUPORTE`**, acima = **`RESISTENCIA`**. Identifica ainda inversão de polaridade (*role reversal*: antiga resistência rompida atuando como suporte ou vice-versa) quando há toques relevantes em ambos os lados cronologicamente.
   - Persiste entre 2 e 6 níveis mais relevantes em `ta_key_region` (`NUMERIC(20,8)`), garantindo que mesmo ativos com `Padrão Gráfico = Nenhum` sempre exibam suportes e resistências reais no gráfico e no painel `Regiões Importantes` (`FR-015`).

3. **Detector Determinístico de Padrões Gráficos Clássicos**:
   - Avalia um catálogo fechado e auditável de padrões clássicos sobre os *swings* detectados na janela de 90–120 dias, usando regressão linear simples em `BigDecimal` (mínimos quadrados exatos sem ponto flutuante binário) e validação geométrica de toques e simetria:
     - `CANAL_DE_ALTA` (*Canal de Alta*): mínimo 2 *swing lows* ascendentes e 2 *swing highs* ascendentes, inclinações positivas quase paralelas (`|slopeHigh - slopeLow| / max(|slopeHigh|, |slopeLow|) <= 0.35`), coeficiente de aderência `R² >= 0.72` e preço respeitando o envelope.
     - `CANAL_DE_BAIXA` (*Canal de Baixa*): simétrico descendente (`slopeHigh < 0`, `slopeLow < 0`, paralelismo `<= 0.35`, `R² >= 0.72`).
     - `FUNDO_DUPLO` (*Fundo Duplo*): dois *swing lows* separados por 10–60 barras com diferença `<= 3.0%` e pico intermediário (*neckline*) com amplitude mínima `>= 5.0%` acima dos fundos.
     - `TOPO_DUPLO` (*Topo Duplo*): simétrico de reversão de topo (`<= 3.0%` entre topos, vale intermediário `>= 5.0%`).
     - `TRIANGULO_ASCENDENTE`, `TRIANGULO_DESCENDENTE`, `TRIANGULO_SIMETRICO`: convergência de linhas de suporte e resistência com pelo menos 4 toques alternados e convergência projetada entre 15% e 85% do comprimento da figura.
     - `OCO` (*Ombro-Cabeça-Ombro*) e `OCOI` (*Ombro-Cabeça-Ombro Invertido*): 3 extremos com cabeça superando ombros em `>= 3.0%`, ombros dentro de `±5.0%` e linha de pescoço definida.
     - `BANDEIRA_DE_ALTA` / `BANDEIRA_DE_BAIXA`: impulso prévio `>= 10%` em 5–15 barras seguido de consolidação contrária em canal estreito de 5–20 barras.
   - Se nenhum candidato atingir o limiar mínimo de qualidade geométrica (`score >= 55`), o ativo recebe explicitamente **`NENHUM`** (`pattern_probability = NULL`, `pattern_stage = NULL`, `chart_geometry.pattern = null`), cumprindo integralmente `FR-005` e `SC-004`.
   - Quando múltiplos candidatos são válidos no mesmo ativo, seleciona-se o padrão de maior pontuação composta (com desempate determinístico por recência e prioridade estrutural).

4. **Cálculo Determinístico de Probabilidade Associada (`55.00%`–`92.00%`)**:
   - Fórmula determinística transparente em `BigDecimal` composta por 4 fatores ponderados:
     - Aderência geométrica (`R²` / precisão dos toques nos pivôs): peso `35%`;
     - Número de toques confirmados na estrutura (`>= 4` toques eleva confiança): peso `25%`;
     - Confirmação de volume relativo no rompimento/formação (quando disponível): peso `20%`;
     - Alinhamento com o sentimento das médias móveis (`SMA 20`/`SMA 50`): peso `20%`.
   - Limitada estritamente ao intervalo `[55.00, 92.00]` para nunca sugerir certeza absoluta (`100%`) e manter postura informativa (`Princípio VI`). Quando `pattern_code = NENHUM`, permanece `NULL`.

5. **Classificador de Estágio do Padrão (`Emergente`, `Rompimento`, `Reteste`, `Histórico`)**:
   - **`EMERGENTE`**: último fechamento permanece dentro da área estrutural do padrão (sem rompimento confirmado da linha de gatilho/pescoço).
   - **`ROMPIMENTO`**: fechamento diário rompeu a linha de gatilho com margem `>= 0.5%` nos últimos `1` a `3` candles diários.
   - **`RETESTE`**: houve rompimento válido entre `4` e `12` candles atrás, o preço retornou à faixa de `±2.0%` da linha rompida (ex.: antiga resistência atuando como suporte) e fechou preservando o lado rompido.
   - **`HISTORICO`**: rompimento ocorreu há mais de `12` candles diários (ou o movimento já alcançou a projeção geométrica de 100% da altura do padrão), mantendo o padrão como contexto estrutural prévio.
   - Cada estágio gera automaticamente seu `stage_rationale` em PT-BR para o tooltip (`FR-007`), especificando o nível de gatilho e o comportamento recente do preço.

### 1.2 Rationale
- **Custo zero e escalabilidade previsível**: analisar 450 ativos (250 Cripto + 200 Ações EUA) em Java puro `BigDecimal` com Virtual Threads / execução particionada consome `< 3 segundos` de CPU e **0 chamadas externas à API de mercado ou de IA** às 07:00 BRT.
- **Auditabilidade e determinismo**: mesmos candles diários produzem exatamente o mesmo sentimento, padrão, probabilidade, estágio, geometria e `Regiões Importantes`, permitindo testes unitários determinísticos (`G7`) e zero alucinação numérica (`G8`).
- **Aderência total ao Princípio II**: elimina qualquer drift binário em criptomoedas abaixo de `$1,00` (até 8 casas decimais).

### 1.3 Alternativas Consideradas
- **Chamar LLM (Gemini/Ollama) às 07:00 para todos os 450 ativos**: Rejeitada — estouraria rapidamente cotas diárias gratuitas (`RPD/RPM`), tornaria o lote lento/frágil e introduziria risco de alucinação de preços e padrões (além de contrariar a Clarificação da Sessão 2026-11-26).
- **Usar `double`/`float`/`DoubleNum` ou bibliotecas Python/TA-Lib via JNI/subprocesso**: Rejeitada — ponto flutuante binário viola o Princípio II; TA-Lib/Python violam a arquitetura de Monólito Modular Java 25 e complicam empacotamento/portabilidade.

---

## 2. Publicação Atômica de Lote Diário, Calendário EUA vs Cripto 24/7 e Prevenção de Leituras Parciais

### 2.1 Decisão
- **Agendamento em `America/Sao_Paulo` (BRT)**:
  - `DailyTechnicalAnalysisScheduler` dispara diariamente às **`07:00 BRT`** (`@Scheduled(cron = "0 0 7 * * *", zone = "America/Sao_Paulo")`) utilizando `Clock` UTC injetável (`shared`) para avaliação testável de datas.
  - Um job auxiliar de recuperação controlada dispara às `07:30 BRT` e `08:00 BRT` exclusivamente se o mercado esperado ainda não tiver um lote `PUBLISHED` para a data corrente (ex.: atraso pontual na ingestão noturna de `004 stocks`).
  - Coordenação distribuída via *PostgreSQL Advisory Lock* (`pg_try_advisory_lock` por chave de mercado) garantindo execução única mesmo em deploy com múltiplas réplicas (`Princípio I`).
- **Calendário independente por mercado (`FR-002`, `FR-003`)**:
  - **`CRYPTO` (Top 250)**: executa **todos os dias da semana (365 dias/ano)** consumindo os candles diários de `002 radar` (`CryptoMarketDataPort`).
  - **`US_STOCKS` (Top 200)**: consulta `UsStocksMarketDataPort` (calendário oficial NYSE/Nasdaq em `America/New_York`). Em fins de semana e feriados oficiais dos EUA, o job **não gera novo lote** e preserva integralmente o último lote `PUBLISHED` de dia útil com sua `analysis_date` original. Em dias úteis norte-americanos, verifica ainda se `latestSourceCloseDate > previousPublishedBatch.sourceOhlcvCloseDate` antes de publicar, evitando sobrescrever o lote com data enganosa caso não haja novo pregão fechado.
- **Máquina de estados e troca atômica (`PROCESSING → PUBLISHED → SUPERSEDED`)**:
  1. Cria registro `ta_daily_batch` em `status = 'PROCESSING'` com `analysis_date` (data civil BRT do lote) e `source_ohlcv_close_date` (data do último candle diário fechado usado).
  2. Executa todo o cálculo determinístico em memória e grava em batch todas as linhas de `ta_asset_analysis` e `ta_key_region` associadas ao novo `batch_id`. Enquanto `status = 'PROCESSING'`, nenhuma query de leitura REST enxerga esse lote (`WHERE status = 'PUBLISHED'`).
  3. Valida cobertura mínima (`>= 90%` do universo esperado com histórico suficiente) e integridade estrutural. Em caso de falha, marca o lote como `FAILED` sem tocar no lote `PUBLISHED` vigente.
  4. Em uma **única transação ACID curta**, promove o lote:
     - Atualiza o lote `PUBLISHED` anterior daquele `market` para `SUPERSEDED` (`superseded_at = NOW()`);
     - Atualiza o novo lote `PROCESSING` para `PUBLISHED` (`published_at = NOW()`);
     - Garantido no banco pelo índice único parcial `UNIQUE (market) WHERE status = 'PUBLISHED'`.
  5. Após `afterCommit`, invalida os caches Spring Cache/Caffeine (`ta-latest-batch`, `ta-analyses-facets`, `ta-analysis-detail`, `ta-analysis-chart`) e publica `TechnicalAnalysisBatchPublishedEvent` via Spring Modulith.
- **Somente o lote válido mais recente (`Clarificação 2`)**: nenhuma rota REST expõe seletor ou listagem de lotes `SUPERSEDED`; uma rotina de saneamento semanal remove lotes `SUPERSEDED`/`FAILED` com mais de 7 dias mantendo o banco enxuto.

### 2.2 Rationale
- Cumpre com precisão matemática `FR-003` e `SC-002`: qualquer leitura antes das 07:00, durante os segundos de processamento ou em fins de semana/feriados nos EUA retorna 100% do último lote válido publicado, com zero mistura de datas e zero tela vazia.
- Desacopla o tempo de cálculo/gravação da janela crítica de visibilidade (a troca de ponteiro `PUBLISHED` dura `< 5 ms`).

### 2.3 Alternativas Consideradas
- **`TRUNCATE` + re-inserção na tabela ativa**: Rejeitada — causaria janelas de tabela vazia ou locks longos bloqueando usuários matinais.
- **Atualização registro-a-registro (`UPSERT` por ticker)**: Rejeitada — exporia mistura de ativos com `Data da Análise` de ontem e de hoje durante o processamento (violação direta de `FR-003`).

---

## 3. Comentário Técnico Sob Demanda em PT-BR com Cache por Lote, Fallback Determinístico e Guardrail Não-Consultivo

### 3.1 Decisão
- **Geração preguiçosa (*lazy on-demand*) ao abrir `Ver análise`**:
  - A abertura do detalhe consulta `GET /api/v1/technical-analysis/analyses/{analysisId}` (`@Transactional(readOnly = true)`), retornando imediatamente todos os dados estruturados, `Regiões Importantes` e o comentário já em cache se outro usuário (ou visita anterior) já o gerou no lote do dia.
  - Quando `commentary_text IS NULL`, o frontend dispara `POST /api/v1/technical-analysis/analyses/{analysisId}/commentary`:
    1. Em transação curta de leitura, verifica se o comentário já foi populado (evita corrida entre cliques simultâneos com lock otimista/deduplicação em memória por `analysisId`).
    2. **Fora de qualquer transação de banco (`Princípio V`)**, invoca `AiAnalysisPort` (`shared` — Spring AI `2.0.2` `ChatClient`):
       - Provedor primário configurável: **Google Gemini Free (`gemini-2.5-flash`)** ou **Ollama Local (`gemma3:12b` / `gemma3:4b`)** (`APP_AI_PROVIDER=gemini|ollama|deterministic`).
       - Protegido por **Resilience4j `CircuitBreaker`** (abre em 50% de falhas / 429) + **`TimeLimiter` (12s)** + **`Bulkhead`**.
       - Protegido na borda HTTP por **Bucket4j `8.22.0`** (`3 req/min` e `15 req/hora` por IP/owner apenas para requisições que realmente disparam inferência em cache-miss; hits de cache já persistido respondem no Read Tier sem consumir cota pesada!).
    3. **Prompt estritamente ancorado + Guardrail de saída (`Princípio VI` / `FR-017`)**:
       - O prompt injeta exclusivamente os fatos reais do lote (`ticker`, `market`, `referencePrice`, `sma20`, `sma50`, `sentiment`, `patternLabel`, `patternProbability`, `patternStage`, `keyRegions`), instruindo resposta em PT-BR concisa (2–3 parágrafos), técnica e estritamente descritiva, proibindo invenção de números e proibindo termos prescritivos.
       - Antes de persistir ou retornar ao cliente, `NonAdvisoryGuardrail` (camada `domain`) executa duas verificações determinísticas:
         - **Filtro anti-prescritivo**: bloqueia expressões imperativas de recomendação (regex case-insensitive cobrindo *"compre"*, *"venda agora"*, *"recomendamos compra/venda"*, *"sinal de entrada obrigatória"*, *"invista"*, *"alocação recomendada"*, *"stop obrigatório"*, etc.).
         - **Sanitização anti-XSS**: remove qualquer marcação HTML via `TextSanitizerPort` (`OWASP Java HTML Sanitizer 20261110.1`) e valida comprimento (`120..1800` caracteres).
       - Se o provedor de IA falhar, exceder cota (`429`/`503`), estourar timeout (`12s`) **ou** violar o `NonAdvisoryGuardrail`, o serviço aciona automaticamente o **`DeterministicCommentaryGenerator`** (em Java puro na camada `domain`), que monta uma leitura técnica rica, natural e 100% factual em PT-BR ancorada nos exatos números de `SMA 20/50`, padrão/estágio (ou ausência `Nenhum`) e suportes/resistências de `Regiões Importantes`.
    4. Em transação curta de escrita (`@Transactional`), persiste `commentary_text`, `commentary_source` (`AI_GEMINI` | `AI_OLLAMA` | `DETERMINISTIC_FALLBACK`) e `commentary_generated_at` na linha de `ta_asset_analysis`. Todas as aberturas subsequentes durante o lote do dia servem diretamente do PostgreSQL/Caffeine com latência `< 30 ms` e **0 chamadas adicionais à IA**.

### 3.2 Rationale
- Garante uso ultrabaixo de cota gratuita de IA (apenas ativos efetivamente abertos em `Ver análise` geram 1 chamada/dia no máximo) com experiência contínua e indistinguível de indisponibilidade em caso de limite de cota.
- Cumpre rigorosamente o Princípio V (jamais manter conexão JDBC/transação aberta durante chamada de IA) e o Princípio VI (zero recomendações imperativas ou números inventados).

### 3.3 Alternativas Consideradas
- **Não persistir o comentário (gerar a cada clique)**: Rejeitada — desperdiçaria cota gratuita e degradaria latência repetidamente.
- **Exibir erro vazio quando a IA estiver fora do ar**: Rejeitada — viola a Clarificação 1 da Sessão 2026-11-26 e o Princípio IV (fallback determinístico obrigatório).

---

## 4. Gráfico Anotado em TradingView Lightweight Charts 5.3 + Tela Cheia em 1 Clique com `ESC` em Camadas

### 4.1 Decisão
- **Biblioteca gráfica**: **TradingView Lightweight Charts `5.3.0`** utilizando estritamente a API v5:
  - `chart.addSeries(CandlestickSeries, { ... })` para o histórico diário (`1d`, últimos 120–180 candles) — **proibido** `chart.addCandlestickSeries(...)` (removido na v5).
  - `chart.addSeries(LineSeries, { ... })` para sobreposição discreta de `SMA 20` e `SMA 50` (dando lastro visual imediato ao tooltip de `Sentimento`).
  - `candlestickSeries.createPriceLine(...)` para linhas horizontais de **Suporte** e **Resistência** (`Regiões Importantes`) com rótulos numéricos exatos e código visual acessível (cor + prefixo textual `SUP` / `RES`).
  - **`ISeriesPrimitive` customizado (`PatternGeometryPrimitive`)** desenhado em Canvas 2D sincronizado com o sistema de coordenadas (`timeToCoordinate` / `priceToCoordinate`) do Lightweight Charts v5 para renderizar polígonos e segmentos do padrão gráfico detectado (`Canal de Alta`/`Baixa` com linhas paralelas e preenchimento translúcido, `Fundo/Topo Duplo` com pivôs e *neckline*, `Triângulos`, `OCO`/`OCOI`, `Bandeiras`). Quando `patternCode === 'NENHUM'`, o primitivo geométrico não é anexado (`FR-015`).
  - `createSeriesMarkers(candlestickSeries, markers)` para destacar pontos de rompimento (`Rompimento`) e reteste (`Reteste`) quando presentes.
- **Endpoint dedicado de dados gráficos (`FR-016`)**:
  - `GET /api/v1/technical-analysis/analyses/{analysisId}/chart` desacopla o carregamento do histórico OHLCV + geometria do carregamento do painel direito (`GET /analyses/{analysisId}` + `POST .../commentary`).
  - No frontend, o painel esquerdo possui query TanStack independente + `React ErrorBoundary`: qualquer erro de rede, HTTP 5xx ou exceção de canvas renderiza um estado amigável com botão **`Tentar novamente`** sem afetar em nada o comentário técnico, `Regiões Importantes` e o aviso não-consultivo no painel direito.
- **Tela cheia em 1 clique com tratamento hierárquico de tecla `ESC` (`FR-012`, `FR-014`, `SC-006`)**:
  - Um botão explícito `Expandir tela cheia` no cabeçalho do painel esquerdo ativa `isChartFullscreen = true`, montando `FullscreenChartOverlay` (portal `fixed inset-0 z-50`) que reutiliza o mesmo componente `AnnotatedTechnicalChart` com `ResizeObserver`, preservando 100% das anotações de S/R e geometria.
  - **Isolamento de `ESC` em camadas**:
    - Enquanto `isChartFullscreen === true`, o listener `keydown` em fase de captura (`{ capture: true }`) intercepta `event.key === 'Escape'`, executa `event.preventDefault()` e `event.stopImmediatePropagation()`, e fecha **exclusivamente** a tela cheia (`setIsChartFullscreen(false)`), devolvendo foco ao botão de expansão em `Ver análise`.
    - Somente quando `isChartFullscreen === false` o modal/painel `Ver análise` escuta `Escape` (ou o botão explícito `Fechar`) para retornar à tabela.
  - **Estado de filtros isolado por aba (`FR-012`)**:
    - Mantido em estado de sessão `Record<'CRYPTO' | 'US_STOCKS', TaFilterState>` (persistido em `sessionStorage` para resiliência na aba do navegador e isolado por mercado), garantindo que abrir/fechar `Ver análise`, entrar/sair da tela cheia e alternar entre `Cripto` e `Ações Americanas (Stocks)` preservem integralmente filtros multicoluna, busca textual e recorte da tabela.

### 4.2 Rationale
- Lightweight Charts `5.3.0` oferece renderização financeira fluida a 60 FPS, zoom/pan nativos e extensibilidade oficial via `ISeriesPrimitive` sem depender de SVG pesado nem de `dangerouslySetInnerHTML`.
- O listener `ESC` em fase de captura elimina o bug clássico de bibliotecas de modal fecharem simultaneamente a tela cheia e o drawer/modal pai (`Ver análise`).

### 4.3 Alternativas Consideradas
- **Renderizar imagens estáticas PNG do gráfico no backend (ex.: JFreeChart)**: Rejeitada — imagens estáticas não permitem zoom, crosshair com leitura precisa de preço/data, adaptação responsiva de viewport nem tela cheia nítida sem pixelização, além de desperdiçar armazenamento.
- **Native Fullscreen API (`element.requestFullscreen()`) exclusivamente**: Rejeitada como único mecanismo — apresenta inconsistências no Safari/iOS mobile e interceptação de `ESC` controlada pelo navegador que frequentemente conflita com listeners de modais; um overlay full-viewport gerenciado pela aplicação (`fixed inset-0`) funciona uniformemente em Desktop e Mobile com controle determinístico da pilha de `ESC`.

---

## 5. Segurança Aplicacional (OWASP ASVS L2), Validação de Filtros e Performance

### 5.1 Decisão
- **Zero SQL Injection em filtros combináveis e ordenação (`G4`)**:
  - Todos os parâmetros de filtro (`market`, `sentiment`, `pattern`, `stages[]`, `query`, `sort`) são recebidos via DTO imutável validado (`@Valid`) e convertidos para enums estritos (`TechnicalAnalysisMarket`, `Sentiment`, `ChartPatternCode`, `Set<PatternStage>`, `AnalysisSortField`).
  - A busca textual `query` (`@Size(max = 60)`) é sanitizada via `TextSanitizerPort`, escapa metacaracteres SQL (`%`, `_`, `\`) e utiliza exclusivamente consultas parametrizadas JPQL/Criteria/native bind parameters — **zero concatenação de strings SQL**.
  - A ordenação (`ORDER BY`) é resolvida exclusivamente a partir do enum allowlist `AnalysisSortField`.
- **Performance alvo (`SC-003`: atualização de tabela filtrada em `<= 2s`, meta técnica `p95 < 250ms`)**:
  - Como cada lote ativo possui no máximo 250 linhas (`CRYPTO`) ou 200 linhas (`US_STOCKS`), índices compostos em `ta_asset_analysis(batch_id, market, sentiment, pattern_code, pattern_stage)` + índices funcionais `LOWER(ticker)` / `LOWER(asset_name)` + cache L1 **Caffeine** (`TTL = 10 min`, invalidado imediatamente no `afterCommit` da publicação atômica do lote) garantem tempo de resposta backend `< 50 ms` (p95).
  - No frontend, `TanStack Query 5.108.4` usa `AbortSignal` para cancelar requisições concorrentes durante digitação rápida na busca (com debounce leve de `200 ms`) e `keepPreviousData` para evitar piscar a tabela.
- **Precisão de serialização JSON (`Jackson 3`)**:
  - `JsonMapper` configurado com `StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN` e DTOs `record` serializando preços unitários e `Regiões Importantes` como strings decimais exatas (ex.: `"0.00001425"`), preservando precisão ponta a ponta até a formatação adaptativa em `USD` no frontend.
- **Cabeçalhos de segurança e erros RFC 9457 (`G4`)**:
  - Herda o `SecurityFilterChain` endurecido do núcleo `shared`: `CSP` estrito (`default-src 'self'`, sem `unsafe-inline` em scripts), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Permissions-Policy` restritiva, `HSTS`, CORS por allowlist, Actuator restrito a `health`/`info` local e erros padronizados `application/problem+json` (RFC 9457) sem stack trace.
  - Bucket4j `8.22.0` protege `GET /api/v1/technical-analysis/**` no Read Tier (`120 req/min`) e `POST /api/v1/technical-analysis/analyses/{id}/commentary` (cache-miss IA) no AI Tier (`3 req/min`, `15 req/hora`), retornando HTTP `429` + `Retry-After` + `ProblemDetail`.

### 5.2 Rationale
- Combina simplicidade operacional com defesa em profundidade (OWASP ASVS Nível 2) desde o primeiro commit, cumprindo integralmente `G1`–`G8` sem necessidade de exceções em `Complexity Tracking`.

### 5.3 Alternativas Consideradas
- **Filtragem apenas no cliente (baixando todos os dados sem suporte de filtro no backend)**: Parcialmente útil como otimização secundária, mas insuficiente como único contrato — manter filtragem tipada e validada no servidor garante contrato API-First limpo, paginação consistente e prontidão para escalar universos futuros além de 250 ativos.
