# Quickstart & Guia de Validação Ponta a Ponta — Bubble (`005-bubble-heatmap`)

Este guia descreve os pré-requisitos, comandos de execução e cenários verificáveis para validar integralmente o módulo **Bubble** (`005-bubble-heatmap`) contra os requisitos `FR-001`–`FR-018`, critérios `SC-001`–`SC-007` e portões constitucionais `G1`–`G8`.

> **Referências de Contrato**:
> - Contrato REST OpenAPI 3.1: [openapi.yaml](contracts/openapi.yaml)
> - Portas Spring Modulith & Deep-Links: [modulith-api.md](contracts/modulith-api.md)
> - Esquema `bb_*` e Máquina de Estados: [data-model.md](data-model.md)
> - Decisões de Pesquisa & Cotas Gratuitas: [research.md](research.md)

---

## 1. Pré-requisitos e Inicialização do Ambiente

1. **Runtime & Ferramentas**:
   - Docker Desktop / Engine em execução (para `timescale/timescaledb:2.31.2-pg18` e Testcontainers `2.0.5`)
   - Java 25 LTS (`java -version`)
   - Node.js 22+ / npm (`node -v`)
2. **Subir PostgreSQL 18 + TimescaleDB e copiar variáveis de ambiente**:
   ```powershell
   Copy-Item infra\.env.example infra\.env -ErrorAction SilentlyContinue
   docker compose -f infra/docker-compose.yml up -d timescaledb
   ```
   *(Nenhuma chave paga é necessária: `brapi.dev /api/quote/list`, B3 `GetPortfolioDay` e Yahoo `.SA` operam gratuitamente; `BRAPI_TOKEN` é opcional via `infra/.env`.)*
3. **Executar Backend e Frontend localmente**:
   ```powershell
   # Terminal 1 — Backend Spring Boot 4.1.3 (aplica Flyway V050..V054 automaticamente)
   cd backend
   .\mvnw.cmd spring-boot:run

   # Terminal 2 — Frontend React 19.3.1 + Vite 8.4.0
   cd frontend
   npm ci
   npm run dev
   ```

---

## 2. Cenários de Validação Funcional (US1–US3)

### Cenário 1 — Visão Padrão Multi-Mercado, Moeda e Inspeção com Atalho em 1 Clique (`US1`, `FR-001`, `FR-002`, `FR-009`, `FR-016`, `FR-018`)
1. Validar o contrato padrão do endpoint `/api/v1/bubble/map`:
   ```powershell
   curl.exe -i "http://localhost:8080/api/v1/bubble/map"
   ```
   - **Resultado esperado**: HTTP `200`, cabeçalhos `ETag`, `Cache-Control: public, max-age=60, stale-while-revalidate=1740`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Content-Security-Policy`; payload com `market: "CRYPTO"`, `timeframe: "24H"`, `metric: "PRICE_CHANGE"`, `appliedRankRange: "1-100"`, `currency: "USD"`, até `100` itens, todos os decimais serializados como strings planas (sem notação científica) e `nonAdvisoryNotice` preenchido.
2. Revalidar cache condicional `304 Not Modified`:
   ```powershell
   curl.exe -i -H 'If-None-Match: <ETAG_ANTERIOR>' "http://localhost:8080/api/v1/bubble/map"
   ```
   - **Resultado esperado**: HTTP `304 Not Modified` sem reenvio do corpo JSON.
3. Validar paridade e moeda em `US_STOCKS` (`USD`) e `B3` (`BRL`) e os 3 modos de atalho em 1 clique:
   ```powershell
   curl.exe -s "http://localhost:8080/api/v1/bubble/assets/CRYPTO/BTC?timeframe=24H"
   curl.exe -s "http://localhost:8080/api/v1/bubble/assets/US_STOCKS/AAPL?timeframe=24H"
   curl.exe -s "http://localhost:8080/api/v1/bubble/assets/B3/PETR4?timeframe=24H"
   ```
   - **Resultado esperado**:
     - `CRYPTO/BTC`: `currency: "USD"`, `deepLink.available: true`, `targetModule: "RADAR_INLINE_CHART"`, `apiPath: "/api/v1/radar/assets/BTC/inline-chart"`.
     - `US_STOCKS/AAPL`: `currency: "USD"`, `deepLink.available: true`, `targetModule: "STOCKS_DETAIL"`, `route: "/stocks/ticker/AAPL"`.
     - `B3/PETR4`: `currency: "BRL"`, `deepLink.available: false`, `targetModule: "NONE"`, contendo `performanceByTimeframe` completo para `1H`, `24H`, `1W`, `1M` e `nonAdvisoryNotice`.
4. Na interface web (`http://localhost:5173/bubble`):
   - Abrir uma bolha por clique/toque e por teclado (`Tab` + `Enter`), conferir que fechar (`ESC` ou botão fechar) preserva intactos mercado, janela, métrica e faixa.
   - Acionar o atalho em 1 clique em `Cripto` (abre modal de gráfico rápido TradingView Lightweight Charts 5.3 preservando o mapa ao fechar) e em `Ações Americanas` (navega para `/stocks/ticker/{symbol}`).

---

### Cenário 2 — Controles Analíticos, Faixa Parcial (`Top 201–250`) e Auto-Clamping (`US2`, `FR-003`–`FR-005`, `FR-013`)
1. Consultar faixa parcial de `CRYPTO` (`201-300`):
   ```powershell
   curl.exe -s "http://localhost:8080/api/v1/bubble/map?market=CRYPTO&timeframe=1W&metric=MARKET_CAP&rankRange=201-300"
   ```
   - **Resultado esperado**: `actualCount: 50`, `rangeStart: 201`, `rangeEnd: 250`, `partialRange: true`, `rankRangeClamped: false`, exatamente 50 itens reais (zero bolhas fictícias).
2. Simular troca de mercado de `CRYPTO` (`201-300`) para `B3` e `US_STOCKS`:
   ```powershell
   curl.exe -s "http://localhost:8080/api/v1/bubble/map?market=B3&timeframe=1M&metric=MARKET_CAP_CHANGE&rankRange=201-300"
   ```
   - **Resultado esperado**: HTTP `200`, `requestedRankRange: "201-300"`, `appliedRankRange: "1-100"`, `rankRangeClamped: true`, `clampReason: "RANK_RANGE_EXCEEDS_MARKET_UNIVERSE"`, preservando `timeframe: "1M"` e `metric: "MARKET_CAP_CHANGE"`.

---

### Cenário 3 — Compressão de Outlier Extremo (`+467%` vs. `-5%..+8%`) (`US1`, `FR-007`, `FR-008`, `SC-005`)
1. Executar teste unitário determinístico de `BubbleScalePolicy` (JUnit 5):
   ```powershell
   cd backend
   .\mvnw.cmd test "-Dtest=BubbleScalePolicyTest"
   ```
   - **Resultado esperado**:
     - Em conjunto de 100 ativos com 99 itens em `[-5%, +8%]` e 1 outlier `+467%` (e outro cenário `+1000%` / `-90%`), o outlier recebe estritamente o maior `visualWeight` (`~0.91`–`0.94`), nenhum ativo de `1%` cai abaixo do piso legível (`>= 0.25`), e 100% dos cálculos ocorrem exclusivamente em `BigDecimal` (zero `double`/`float`).
     - Ativo com `mcap_delta = null` recebe `marketCapChangeAvailable: false` e `visualWeight: "0.0000"` permanecendo visível e selecionável.
2. Verificar visualmente no teste frontend (`Vitest` / Playwright): 100% das 100 bolhas permanecem dentro das fronteiras `[r, W-r] × [r, H-r]` do `<canvas>` sem sobreposição de rótulos.

---

### Cenário 4 — Sessões Independentes EUA vs. B3, Pré-Mercado `1h` Zerado (`0,0%`) e Feriados Assimétricos (`US3`, `FR-010`–`FR-012`, `SC-004`)
1. Consultar estado vivo de sessões independentes:
   ```powershell
   curl.exe -s "http://localhost:8080/api/v1/bubble/sessions"
   ```
   - **Resultado esperado**: 3 objetos (`CRYPTO`, `US_STOCKS`, `B3`) com fusos explícitos (`UTC`, `America/New_York`, `America/Sao_Paulo`), `status` independente e `referenceCloseAt` em UTC sempre que `US_STOCKS` ou `B3` estiver em `PRE_MARKET` ou `CLOSED`.
2. Executar a suíte determinística de relógio fixo (`Clock.fixed`) cobrindo os cenários críticos de bolsa:
   ```powershell
   cd backend
   .\mvnw.cmd test "-Dtest=MarketSessionEvaluatorTest,BubbleMapPreMarketIntegrationTest"
   ```
   - **Casos validados obrigatoriamente**:
     - **Abertura assimétrica (10:15 BRT em janeiro / 08:15 EST)**: `B3 = OPEN` (avaliado sobre `bb_market_calendar_holiday`, variações `1H` reais), `US_STOCKS = PRE_MARKET` (consumido estritamente de `004` via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`, `1H` 100% zerado `0.0000`, `direction: NEUTRAL`, `uniformSizingApplied: true` em `PRICE_CHANGE`, proporção de porte preservada em `MARKET_CAP`), `CRYPTO = CONTINUOUS_24_7`.
     - **Feriado exclusivo EUA (Dia de Ação de Graças)**: `US_STOCKS = CLOSED` (resolvido estritamente via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` sobre `st_us_market_holiday` de `004`, zero duplicação em `bb_*`; `holidayName` preenchido, `1H` zerado `0,0%`, `24H`/`1W`/`1M` com `referenceCloseAt` do pregão anterior), enquanto `B3 = OPEN` e `CRYPTO = CONTINUOUS_24_7`.
     - **Feriado exclusivo Brasil (Dia da Consciência Negra — 20/11)**: `B3 = CLOSED` (resolvido em `bb_market_calendar_holiday` restrito a `CHECK (market = 'B3')`, `1H` zerado `0,0%`), enquanto `US_STOCKS = OPEN` e `CRYPTO = CONTINUOUS_24_7`.
     - **Transição `PRE_MARKET` → `OPEN` (`FR-011`)**: às `09:31 ET` antes do primeiro tick pós-abertura, `awaitingOpeningData: true` mantém `1H` zerado (zero dado obsoleto do dia anterior); assim que chega snapshot `capturedAt >= 09:30 ET`, transiciona de forma limpa para variações intradiárias reais.
     - **Fim de semana**: `US_STOCKS` e `B3` = `CLOSED` (`1H = 0,0%`; `24H`/`1W`/`1M` ancorados no fechamento de sexta-feira); `CRYPTO` permanece ativo 24/7.

---

### Cenário 5 — Trocas Rápidas Consecutivas com `AbortController`, Responsividade e Falha Localizada (`US2`, `US3`, `FR-014`, `FR-015`, `FR-017`, `SC-006`, `SC-007`)
1. Executar testes automatizados de frontend (tipagem estrita + Vitest + simulação de race condition + mobile/rotação):
   ```powershell
   cd frontend
   npx tsc --noEmit
   npx vitest run src/features/bubble
   ```
   - **Casos validados obrigatoriamente**:
     - **Race condition (`SC-006`)**: disparar 6 trocas rápidas combinadas em <3s com latência simulada invertida (1ª resposta atrasada em 1200ms, 6ª resposta em 80ms); confirmar que `AbortController` cancela as intermediárias e o mapa exibe exclusivamente a 6ª combinação selecionada.
     - **Responsividade & rotação (`FR-015`)**: testar viewports `1440×900`, `375×667` (retrato) e `667×375` (paisagem), verificando ausência de rolagem horizontal (`scrollWidth <= clientWidth`), bottom sheet acessível no mobile e preservação de filtros ao redimensionar.
     - **Falha localizada (`FR-017`)**: simular HTTP `503` (`UPSTREAM_UNAVAILABLE`) exclusivamente para `B3`; validar exibição de estado amigável com botão **"Tentar novamente"** sem corromper o canvas e sem bloquear alternância imediata para `CRYPTO` ou `US_STOCKS`.

---

## 3. Validação da Pirâmide de Testes, Arquitetura e Segurança (`G1`–`G8`)

### 3.1 Integração Real (Testcontainers PostgreSQL 18 + TimescaleDB + Flyway `V050`–`V054`)
```powershell
cd backend
.\mvnw.cmd test "-Dtest=com.cryptostocks.bubble.**.*IntegrationTest"
```
- **Resultado esperado**: container `timescale/timescaledb:2.31.2-pg18` sobe via Testcontainers `2.0.5`, aplica migrações `V050`–`V054` com `ddl-auto=validate`, comprova criação da hipertabela `bb_b3_quote_snapshot`, precisão exata `NUMERIC(20,8)`/`NUMERIC(28,8)` sem perda em micro-caps (`0.00000001`), retenção configurada para 60 dias, restrição `CHECK (market = 'B3')` em `bb_market_calendar_holiday` (rejeitando qualquer inserção `US_STOCKS` para garantir zero duplicação de `st_us_market_holiday`) e zero acoplamento a tabelas externas.

### 3.2 Fronteiras Spring Modulith & ArchUnit (`G1`, `G2`, `G6`)
```powershell
cd backend
.\mvnw.cmd test "-Dtest=ArchitectureModularityTest,BubbleArchitectureTest"
```
- **Resultado esperado**: `ApplicationModules.verify()` passa com zero ciclos e zero acessos a pacotes internos de `radar`/`stocks`; ArchUnit comprova `bubble.domain` 100% livre de Spring/JPA/Jackson/HTTP e 100% livre de `double`/`float`.

### 3.3 Contrato REST, Segurança OWASP ASVS, Anti-SSRF e Rate Limiting (`G4`)
```powershell
cd backend
.\mvnw.cmd test "-Dtest=BubbleWebSecurityTest,B3OutboundSsrfTest"
```
- **Validações obrigatórias**:
  - Parâmetros inválidos (`market=INVALID`, `rankRange=1-9999`, `symbol=<script>alert(1)</script>`, `symbol=../../etc/passwd`) retornam HTTP `400`/`422` em `application/problem+json` (RFC 9457) sem stack trace nem nomes de classe Java.
  - Cabeçalhos de segurança presentes em 100% das respostas (`CSP`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`) e CORS rejeitando origem fora da allowlist.
  - Exceder o limite Bucket4j de leitura (`> 120 req/min`) retorna HTTP `429` com RFC 9457 (`code: "RATE_LIMIT_EXCEEDED"`) e `Retry-After`.
  - `OutboundUrlValidator` bloqueia qualquer tentativa de redirect externo, esquema `http://`, IP privado RFC1918 ou `169.254.169.254` nos adaptadores `brapi.dev` / B3 / Yahoo `.SA`.

### 3.4 Cadeia de Suprimentos (CVE Scan & SBOM — `G7`)
```powershell
# Backend — OWASP Dependency-Check + CycloneDX SBOM
cd backend
.\mvnw.cmd org.owasp:dependency-check-maven:check org.cyclonedx:cyclonedx-maven-plugin:makeAggregateBom

# Frontend — Auditoria de dependências
cd ..\frontend
npm audit --audit-level=high
```
- **Resultado esperado**: 0 vulnerabilidades críticas/altas não mitigadas (CVSS >= 7.0) e SBOM CycloneDX gerado em `backend/target/bom.json`.
