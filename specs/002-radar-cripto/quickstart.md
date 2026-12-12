# Guia Rápido de Validação (`quickstart.md`): Radar Cripto (`002`)

**Feature**: `002-radar-cripto`  
**Contratos de Referência**: [openapi.yaml](./contracts/openapi.yaml) | [modulith-api.md](./contracts/modulith-api.md) | [data-model.md](./data-model.md)  
**Finalidade**: Validar de ponta a ponta os cenários de negócio (`US1`–`US5`), determinismo matemático em `BigDecimal`, segurança OWASP ASVS (whitelist anti-SQLi e headers), degradação graciosa em fontes gratuitas e conformidade arquitetural (`Spring Modulith` + `ArchUnit` + `Testcontainers`).

---

## 1. Pré-requisitos

- **Java 25 LTS** (Eclipse Temurin `25.x`)
- **Node.js 22+ / npm** (frontend React `19.3.1` + TypeScript `7.0.2` + Vite `8.4.0`)
- **Docker** em execução (para `timescale/timescaledb:2.31.2-pg18` e Testcontainers `2.0.5`)
- Arquivo `infra/.env` criado a partir de `infra/.env.example` (a chave gratuita `COINGECKO_API_KEY` é opcional; sem chave o adaptador entra automaticamente no modo escalonado de 30 min sem falhar).

---

## 2. Subida do Ambiente Local

```powershell
# 1. Subir PostgreSQL 18 + TimescaleDB 2.31.2
docker compose -f infra/docker-compose.yml up -d timescaledb

# 2. Iniciar o backend Spring Boot 4.1.3 (executa Flyway V001..V029 automaticamente)
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"

# 3. Em outro terminal, iniciar o frontend Vite 8.4
cd frontend
npm ci
npm run dev
```

**Resultado esperado na inicialização**:
- Flyway aplica `V020`–`V024` sem erros e Hibernate valida o schema (`ddl-auto=validate`).
- `GET http://localhost:8080/actuator/health` retorna `200 OK` (`{"status":"UP"}`) sem expor detalhes internos (`show-details=never`).
- `GET http://localhost:8080/api/v1/radar/metadata` retorna as 11 visões técnicas, `universeSize: 250`, `indicatorCadenceMinutes: 5`, `macroCadenceMinutes: 15` e o `nonAdvisoryNotice`.

---

## 3. Pirâmide de Testes Automatizados (Backend + Arquitetura + Frontend + Supply Chain)

```powershell
# 3.1 Testes unitários puros do domínio Radar (BigDecimal, RSI, Stoch, Supertrend, Attention Volume, Pivot Points, Filter Whitelist)
cd backend
.\mvnw.cmd test "-Dtest=com.cryptostocks.radar.domain.**"

# 3.2 Testes de integração reais com Testcontainers (PostgreSQL 18 + TimescaleDB + Flyway V020..V024 + Spring Modulith Outbox)
.\mvnw.cmd test "-Dtest=com.cryptostocks.radar.adapter.out.persistence.**,com.cryptostocks.radar.ModulithEventIntegrationTest"

# 3.3 Testes de contrato REST e Segurança OWASP (MockMvc, headers CSP/nosniff/DENY, RFC 9457, SQLi whitelist, Bucket4j 429)
.\mvnw.cmd test "-Dtest=com.cryptostocks.radar.adapter.in.web.**"

# 3.4 Verificação arquitetural Spring Modulith + ArchUnit (zero ciclos, zero frameworks em domain, zero double/float)
.\mvnw.cmd test "-Dtest=com.cryptostocks.ArchitectureModularityTest"

# 3.5 Supply Chain SCA + SBOM CycloneDX (Gate G7)
.\mvnw.cmd verify "-Psecurity-audit"

# 3.6 Frontend: TypeScript strict + Vitest + auditoria npm
cd ..\frontend
npx tsc --noEmit
npm run test -- src/features/radar
npm audit --audit-level=high
```

---

## 4. Cenários de Validação Ponta a Ponta (`US1` – `US5`)

### Cenário V1 — Cabeçalho Macro Persistente e Degradação Parcial Isolada (`US1`, `FR-001`, `FR-002`)
1. Consultar `GET http://localhost:8080/api/v1/radar/macro`.
2. **Validar**:
   - Exatamente 4 itens: `BTC_DAILY_SENTIMENT`, `BTC_DOMINANCE`, `USD_TREND`, `GOLD_TREND`.
   - Cabeçalhos HTTP de segurança presentes (`Content-Security-Policy`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`).
   - `nonAdvisoryNotice` presente.
3. **Teste de falha isolada**: simular timeout do provedor de `GOLD_TREND` (via WireMock no teste de integração).
   - **Validar**: `GOLD_TREND` retorna `status: "STALE"`, `stale: true`, mantendo `numericValue` e `sourceAsOf` da última leitura válida (ou `status: "UNAVAILABLE"` sem leitura prévia), enquanto os outros 3 indicadores permanecem `FRESH` e todas as 11 tabelas seguem respondendo `200 OK`.

### Cenário V2 — `BTC x ALT`, `Performance`, Filtro Encadeado AND, Contradição e Gráfico Inline (`US1`, `FR-004`–`FR-013`, `SC-001`, `SC-002`)
1. Executar `POST http://localhost:8080/api/v1/radar/btc-alt/query` com duas regras encadeadas AND:
   ```json
   {
     "conditions": [
       { "field": "btcRel1d", "operator": "GTE", "value": "10" },
       { "field": "btcRel30d", "operator": "GT", "value": "20" }
     ],
     "sort": "btcRel1d,desc",
     "page": 0,
     "size": 50
   }
   ```
   - **Validar**: todos os itens retornados atendem simultaneamente às duas condições, trazem `rank` e ordenam nulos (`—`) por último (`NULLS LAST`).
2. Testar filtro contraditório (`btcRel1d >= 10` E `btcRel1d < 0`):
   - **Validar**: resposta `200 OK` com `items: []`, `totalElements: 0`, `emptyReason: "NO_MATCHING_ASSETS"` e `contradictoryFiltersDetected: true` (na UI, critérios permanecem editáveis com botão **Limpar** em 1 clique).
3. Testar `Performance` antiaramadilha (`POST /api/v1/radar/performance/query` com `perf1d > 0` E `trendShortTerm IN ["ALTA","ALTA_FORTE"]`).
   - **Validar**: ativos com retorno diário positivo porém `trendShortTerm = BAIXA` ou `BAIXA_FORTE` ficam excluídos.
4. Na UI (página 2 filtrada/ordenada), clicar no botão de gráfico inline de uma linha → chamar `GET /api/v1/radar/assets/SOL/inline-chart?timeframe=4h` → alternar para `30m`, `1h`, `1d`, `1w` → pressionar `ESC` ou **Fechar**.
   - **Validar**: renderização multi-pane no Lightweight Charts `5.3` (Preço + Volume + RSI) em `USD` padrão; ao fechar, a tabela retorna exatamente à página 2 com os filtros e ordenação preservados.

### Cenário V3 — `Tendências`, `RSI` (Limiares Exatos 30/70 + Faixa Neutra) e `Estocástico` (`US2`, `FR-014`–`FR-018`)
1. Consultar `POST /api/v1/radar/trends/query` com `trendShortTerm = ALTA_FORTE`:
   - **Validar**: 3 colunas de estado + 3 colunas de transição (ex.: `Alta → Alta Forte`), preservando divergências entre Curto e Longo Prazo.
2. Consultar `POST /api/v1/radar/rsi/query` com `rsi4h >= 45`, `rsi4h <= 55`, `rsi1d >= 45`, `rsi1d <= 55` e `rank <= 100`:
   - **Validar**: todos os ativos exibem as 8 colunas numéricas, `rank <= 100` e `rsi4hZone = "NEUTRO"`, `rsi1dZone = "NEUTRO"`.
   - **Validar nos testes unitários de fronteira**: `29.9999 → SOBREVENDIDO` (vermelho), `30.0000 → NEUTRO` (cinza), `70.0000 → NEUTRO` (cinza), `70.0001 → SOBRECOMPRADO` (verde).
3. Consultar `POST /api/v1/radar/stochastic/query`:
   - **Validar**: `stochFastValue`/`stochFastStatus` e `stochSlowValue`/`stochSlowStatus` calculados independentemente (permitindo divergência Rápido `SOBREVENDIDO` vs. Lento `NEUTRO`).

### Cenário V4 — `Supertrend` (Empate Exato), `Volume de Atenção (>= 2×)`, `MACD` (Stablecoins) e `Bollinger` (`US3`, `FR-019`–`FR-022`)
1. **Supertrend** (`POST /api/v1/radar/supertrend/query` com `supertrend1dDir = ALTA` E `supertrend4hDir = ALTA`, `sort = "rank,asc"`):
   - **Validar**: ordenação por liquidez (`Rank` crescente) e testes unitários comprovando `price > flip → ALTA`, `price < flip → BAIXA`, `price == flip → direção anterior mantida`.
2. **Volume de Atenção** (`POST /api/v1/radar/attention-volume/query`):
   - **Validar**: apenas ativos com `attentionVolumeRatio >= 2.0000`, `attentionVolumeDirection` (`POSITIVO`/`NEGATIVO`), zero rótulo de compra/venda.
3. **MACD** (`POST /api/v1/radar/macd/query`):
   - **Validar**: stablecoins (`USDT`, `USDC`, `PYUSD`) **presentes** na resposta com `isStablecoin: true` e `macdStatus` válido (`POSITIVO`/`NEGATIVO`) durante cenários de queda.
4. **Bollinger** (`POST /api/v1/radar/bollinger/query`):
   - **Validar**: ativo dentro das bandas retorna `bbUpperPosition: "ABAIXO"` e `bbLowerPosition: "ACIMA"`; abrir gráfico inline envia `overlays=BOLLINGER` e retorna `bollingerOverlay[]` plotado sobre o preço.

### Cenário V5 — `SMA / EMA`, `Suportes e Resistências` (Pivot Points Clássicos + Precisão Adaptativa) e Histórico Curto (`US4`, `FR-023`–`FR-026`)
1. **SMA / EMA** (`POST /api/v1/radar/moving-averages/query`):
   - Alternar `maType: "SMA"` e `maType: "EMA"` e filtrar `ema12Vs50_4h = ACIMA` E `ema12Vs50_1d = ACIMA`.
   - **Validar**: matriz `9 vs 12/26/50/100` reflete o tipo escolhido e a matriz `EMA 12 x EMA 50` filtra corretamente `1h/4h/1d`.
2. **Suportes e Resistências** (`POST /api/v1/radar/support-resistance/query`):
   - **Validar**: `method: "CLASSIC_DAILY_PIVOT_POINTS"`, invariante `S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3` em 100% das linhas válidas; ativo `>= $1,00` (ex.: `BTC`) com `priceDecimalPlaces >= 2` e micro-token `< $1,00` (ex.: `$0.00001234`) com até `8` casas decimais preservando níveis distintos sem colisão; botão de cópia em 1 clique funcional na UI.
3. **Ativo recém-listado (histórico curto)**:
   - Inserir fixture de ativo com apenas 15 dias de candles `1d` → verificar `null` (`—` na UI) em `btcRel120d`, `perf1y`, `ma9Vs100` e `rsi1w`, mantendo `perf1d`, `perf1w`, `rsi1h`, `rsi4h` e `support1..3`/`resistance1..3` preenchidos, e posicionamento ao final em ordenação ASC e DESC (`NULLS LAST`).

### Cenário V6 — Favoritos Unificados (`001` ↔ `002`) e Limpeza Segura Entre Telas (`US5`, `FR-007`, `FR-008`, `SC-004`)
1. Marcar `BTC`, `ETH`, `SOL` via `PUT /api/v1/radar/favorites/{symbol}`.
2. Consultar `GET /api/v1/portfolio/favorites`: os mesmos 3 símbolos aparecem imediatamente sob o mesmo `owner_id` (RLS via `com.cryptostocks.shared.port.FavoritePort`).
3. Consultar qualquer uma das 11 visões com `favoritesOnly: true`: retornam exclusivamente os 3 símbolos.
4. Na UI, estar em `RSI` com `rsi4h >= 62` + `Favoritos` ligado e navegar para `Bollinger`: o filtro `rsi4h >= 62` é limpo automaticamente sem erro, enquanto o cabeçalho macro e `Favoritos` permanecem ativos.
5. Remover todos os favoritos e consultar com `favoritesOnly: true`: resposta `200 OK` com `items: []` e `emptyReason: "NO_FAVORITES_SELECTED"`.

---

## 5. Validação de Segurança OWASP ASVS (Whitelist Anti-SQLi e Controles G4)

1. **Tentativa de SQL Injection em `field` e `sort`**:
   Enviar `POST /api/v1/radar/rsi/query` com `{"conditions":[{"field":"rsi4h; DROP TABLE rd_asset_snapshot--","operator":"GTE","value":"50"}]}` ou `{"sort":"rank,desc; SELECT pg_sleep(5)"}`.
   - **Resultado esperado**: HTTP `422 Unprocessable Entity` com `Content-Type: application/problem+json` (`code: "VALIDATION_ERROR"`), zero SQL executado e zero stack trace na resposta.
2. **Tentativa de campo de outra visão**:
   Enviar `{"conditions":[{"field":"btcRel1d","operator":"GTE","value":"5"}]}` para `/api/v1/radar/bollinger/query`.
   - **Resultado esperado**: HTTP `422` RFC 9457 (`VALIDATION_ERROR`).
3. **Estouro de Rate Limit (Bucket4j)**:
   Disparar rajada acima do *Read Tier* (`120 req/min`, burst `40`).
   - **Resultado esperado**: HTTP `429 Too Many Requests` com cabeçalho `Retry-After` e payload RFC 9457 (`code: "RATE_LIMIT_EXCEEDED"`).
4. **Verificação de Zero Chamadas Externas Duplicadas (`G5`)**:
   Ao concluir o ciclo de 5 min em `radar`, confirmar no teste de integração que `RadarCycleCompletedEvent` é gravado em `event_publication`, acordando consumidores sem nenhuma requisição adicional à Binance ou CoinGecko.
