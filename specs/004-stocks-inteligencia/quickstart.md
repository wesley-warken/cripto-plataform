# Guia de Validação Quickstart: Inteligência de Ações Americanas (`004-stocks-inteligencia`)

Este guia descreve os pré-requisitos, comandos de execução e cenários verificáveis de ponta a ponta para comprovar que o módulo `com.cryptostocks.stocks` atende às Histórias de Usuário **US1–US5**, às **13 subvisões** e aos portões constitucionais **G1–G8**.

> **Referências Normativas** (sem duplicar definições neste documento):
> - Contrato REST completo: [contracts/openapi.yaml](contracts/openapi.yaml)
> - Contratos Spring Modulith & Eventos: [contracts/modulith-api.md](contracts/modulith-api.md)
> - Schema PostgreSQL/TimescaleDB & Flyway `V040`–`V046` (bloco exclusivo `V040`–`V049`; 3 slots livres `V047`–`V049`): [data-model.md](data-model.md)
> - Decisões de fontes gratuitas, calendário NYSE/Nasdaq e IA/fallback: [research.md](research.md)

---

## 1. Pré-requisitos e Inicialização do Ambiente Local

### Pré-requisitos
- **Java 25 LTS** (Eclipse Temurin `25.x`) + Maven Wrapper (`./mvnw` / `.\mvnw.cmd`)
- **Node.js 22 LTS** + `npm` (para frontend React 19.3 + TypeScript 7.0 + Vite 8.4)
- **Docker** (com suporte a Testcontainers e `timescale/timescaledb:2.31.2-pg18`)
- Variáveis de ambiente em `infra/.env` (a partir de `infra/.env.example`):
  - `SEC_EDGAR_USER_AGENT="CryptoStocksPlatform dev@localhost"` (obrigatório pelo SEC EDGAR)
  - `FINNHUB_API_KEY` (opcional gratuito; sistema opera com fallback Yahoo + SEC caso omitida)
  - `FRED_API_KEY` (opcional gratuito para séries macroeconômicas oficiais)
  - `GEMINI_API_KEY` **ou** `APP_AI_PROVIDER=ollama` (ambos opcionais — se omitidos ou com cota esgotada, o fallback determinístico PT-BR é acionado automaticamente)

### Comandos de Inicialização
```powershell
# 1. Subir PostgreSQL 18 + TimescaleDB 2.31.2 (perfil local-ai opcional para Ollama)
docker compose -f infra/docker-compose.yml up -d timescaledb

# 2. Subir backend (executa migrações Flyway V001..V079 incluindo V040..V046, com V047..V049 livres, e ddl-auto=validate)
cd backend
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev

# 3. Subir frontend React/Vite em outro terminal
cd ..\frontend
npm ci
npm run dev
```

---

## 2. Cenários de Validação Funcional (US1–US5 e Todas as 13 Subvisões)

### Cenário 1 — US1: `Overview` (Macro, Destaques, Setores com Amostra e 7 Blocos Resumo) e `Mercado` (Top 200)
1. Acessar `GET /api/v1/stocks/overview?sectorPeriod=DAY` e abrir a rota SPA `/stocks/overview` no navegador.
   - **Resultado esperado**: navegação ativa para todas as 13 subvisões com selo explícito de foco em ações dos EUA; faixa macro contendo `Ibovespa`, `S&P 500`, `Nasdaq` e `Dólar` (`USD/BRL` reusado de `shared`) com horário/status; 3 cartões (`Maiores Altas`, `Maiores Baixas`, `Maior Volume`).
   - **Guardrails verificados**:
     - Em `Maiores Altas`, ativos com `marketCapUsd < $2B` ou baixa liquidez exibem `lowLiquidityWarning: true` e capitalização/liquidez visível.
     - Em `Maior Volume`, ações com queda diária exibem `priceDirection: "DOWN"`, sinal negativo `-` e legenda explicando que volume soma compras e vendas.
2. Acionar `Expandir` (`GET /api/v1/stocks/overview/highlights/MOST_ACTIVE`) e alternar o `Panorama Setorial` entre `DAY`, `WEEK`, `MONTH` e `YEAR`, clicando em seguida em um setor de amostra reduzida (`GET /api/v1/stocks/overview/sectors/LIFE_SCIENCES?period=MONTH`).
   - **Resultado esperado**: contagem explícita `monitoredStockCount` em todo cartão setorial (`smallSampleWarning: true` quando `< 8`), drill-down com todas as ações constituintes e navegação em 1 clique ao `Detalhe da Ação`.
3. Acessar `GET /api/v1/stocks/market?sector=INFORMATION_TECHNOLOGY&rsiMax=40&sort=peRatio,asc` e validar `Mercado`.
   - **Resultado esperado**: 12 colunas completas (`FR-008`), filtros combinados funcionando, empresas com prejuízo (`peRatio: null`) ou patrimônio negativo (`roePct: null`) exibindo `—` e posicionadas **ao final da lista** (`NULLS LAST`) tanto em `ASC` quanto em `DESC`; combinação sem correspondência exibe estado vazio com botão `"Limpar filtros"`.

### Cenário 2 — US2: `Detalhe da Ação` (Seletor Rápido, Blocos PT-BR, Reação Pós-Balanço, 5 Anos) e `Comparar` (Máx. 3)
1. Abrir `GET /api/v1/stocks/tickers/NVDA?chartRange=FIVE_YEARS` e alternar via seletor rápido (`GET /api/v1/stocks/tickers/search?q=AAPL`) para `AAPL` sem voltar à tabela `Mercado`.
   - **Resultado esperado**: gráfico Lightweight Charts v5 renderizado sem erros, 3 blocos qualitativos PT-BR (`Informações a Favor`, `Pontos de Atenção`, `Informações de Risco`) com aviso não-consultivo, `Insiders`, `Notícias` filtradas e `Panorama de 5 Anos` (para empresa com IPO recente `< 5 anos`, verificar `hasFullFiveYears: false` e selo informativo de data inicial).
2. Validar caso de **reação inversa pós-balanço** em `earningsHistory` (ex.: `epsSurprisePct > 0` e `priceReactionPct < 0`).
   - **Resultado esperado**: ambos os valores e sinais opostos são exibidos fielmente sem inferência automática (`SC-004`).
3. Testar `Comparar`:
   - Chamada válida: `GET /api/v1/stocks/compare?tickers=AAPL,MSFT,GOOGL&range=ONE_YEAR` → HTTP `200`, 3 séries normalizadas em retorno `%` + tabela lado a lado.
   - Limite excedido (4 ações): `GET /api/v1/stocks/compare?tickers=AAPL,MSFT,GOOGL,NVDA` → HTTP `422` (`application/problem+json`, `code: "COMPARE_LIMIT_EXCEEDED"`).
   - Duplicata: `GET /api/v1/stocks/compare?tickers=AAPL,AAPL` → HTTP `422` (`code: "DUPLICATE_TICKER_IN_COMPARE"`).
   - Na UI: ao tentar adicionar a 4ª ação ou duplicar uma existente, a inclusão é bloqueada com mensagem clara mantendo intactas as 3 selecionadas (`SC-005`).

### Cenário 3 — US3: `Balanço`, `Notícias`, `Calendário Econômico (EUA)` e Degradação Isolada
1. Alternar os 4 filtros em `GET /api/v1/stocks/earnings?horizon=TODAY|NEXT_7_DAYS|NEXT_30_DAYS|ALL`.
   - **Resultado esperado**: eventos futuros (`SCHEDULED`) exibem `epsActual: null` (`—` / `Aguardando`); eventos divulgados (`REPORTED`) exibem resultado efetivo, surpresa `%` e `priceReactionPct`.
2. Filtrar notícias em `GET /api/v1/stocks/news?q=Nvidia` → feed cronológico decrescente com links validados `https://` e clique direto para `NVDA`.
3. Consultar `GET /api/v1/stocks/economic-calendar?date=2026-11-25&importance=3`.
   - **Resultado esperado**: fuso explícito (`America/Sao_Paulo`), indicador de 3 pontos (`importanceLevel: 3`), campos `Atual` (`—` se pendente), `Projeção` e `Anterior`; em data sem eventos, retorna `emptyPeriodMessagePtBr` sem erro.
4. **Simulação de falha parcial isolada (`FR-035`)**: forçar falha/timeout no adaptador de `Notícias` ou `Calendário Econômico` via perfil de teste/WireMock.
   - **Resultado esperado**: `st_subview_freshness` da subvisão afetada retorna `status: "DEGRADED"`, `stale: true`, `lastValidAsOfUtc` preservado e `userNoticePtBr` amigável (sem stack trace); `Overview`, `Mercado`, `Balanço` e demais 11 subvisões permanecem `FRESH` (`stale: false`) e 100% operacionais.

### Cenário 4 — US4: `Insiders`, `Fundos (13F)`, `ETFs` e `Dividendos`
1. `GET /api/v1/stocks/insiders?ticker=NVDA&transactionType=SELL&sort=transactionDate,desc` → lista transações com cargo, quantidade, valor em `USD` e data.
2. `GET /api/v1/stocks/funds` e `GET /api/v1/stocks/funds/{id}/holdings` → retorna retorno trimestral, contagens (`novas entradas`, `aumentos`, `saídas`), peso `%` por posição (`portfolioWeightPct`), `quarterEndDate` e **aviso permanente de defasagem trimestral do Formulário 13F** (`SC-007`).
3. `GET /api/v1/stocks/etfs?category=THEMATIC` e `GET /api/v1/stocks/etfs/SPY/constituents` → pesos das ações constituintes e clique em 1 passo para `Detalhe da Ação`.
4. `GET /api/v1/stocks/dividends?sort=annualizedYieldPct,desc` → valores em `USD`, *dividend yield* e datas de referência/pagamento.

### Cenário 5 — US5: `Aceleração` (0–100), `Relatórios` (2×/Dia Útil + Feriado/Fim de Semana) e Fallback Determinístico de IA
1. `GET /api/v1/stocks/acceleration` → todos os cartões apresentam `0 <= score <= 100`, `stageColor` (`GREEN`/`YELLOW`/`CYAN`), `scoreBreakdown` determinístico, `explanationPtBr`, `recentNews` e `nonAdvisoryDisclaimer` (zero recomendação imperativa de compra/venda).
2. **Teste de Fallback Determinístico de IA**: remover/invalidar `GEMINI_API_KEY` (com Ollama desabilitado) e acionar geração de contexto qualitativo (`Detalhe da Ação`), `Aceleração` e `Relatório`.
   - **Resultado esperado**: publicação concluída com `generationSource: "DETERMINISTIC_FALLBACK"`, texto coerente em PT-BR ancorado exclusivamente nos números reais persistidos e aviso não-consultivo intacto.
3. **Guarda de Fins de Semana e Feriados nos `Relatórios` (`SC-009`)**: executar o scheduler com `Clock` fixado em um sábado (`2026-11-28`) e em um feriado NYSE (`2026-11-26` Thanksgiving).
   - **Resultado esperado**: **zero** registros novos inseridos em `st_daily_report`; `GET /api/v1/stocks/reports` retorna `isTradingDayToday: false`, a edição mais recente do último dia útil anterior e `nextExpectedPublicationAtUtc` apontando para o próximo pregão regular às `07:50 BRT`.

### Cenário 6 — Hardening de Failover Automático `403`/`429` em Yahoo Finance (`cookie+crumb`) e `api.nasdaq.com`
1. **Simulação via WireMock (teste automatizado executável)**:
   ```powershell
   cd backend
   .\mvnw.cmd test -Dtest="com.cryptostocks.stocks.adapter.out.marketdata.YahooAndNasdaqFailover403_429IT"
   ```
   - Configurar stubs WireMock simulando:
     - `Yahoo Finance` (`fc.yahoo.com` / `query1.finance.yahoo.com/v7/finance/quote`) respondendo HTTP **`403 Forbidden`** (crumb inválido/WAF) seguido de HTTP **`429 Too Many Requests`** com `Retry-After: 60`;
     - `api.nasdaq.com` (`/api/calendar/economicevents`, `/api/calendar/dividends`, `/api/ipo/calendar`) respondendo HTTP **`403 Forbidden`** e **`429 Too Many Requests`**;
     - Stubs saudáveis para **Finnhub Free** (`/quote`, `/stock/metric`, `/calendar/earnings`, `/calendar/ipo`), **SEC EDGAR** (`companyfacts`, `8-K`, `Form 4`, `13F-HR`) e **FRED** (`/fred/releases/dates`, `SP500`, `NASDAQCOM`, `CPIAUCSL`).
2. **Acionar ciclos de atualização e consultar os endpoints `/api/v1/stocks/**`**:
   - `GET /api/v1/stocks/overview?sectorPeriod=DAY`
   - `GET /api/v1/stocks/market?page=0&size=50&sort=marketCapUsd,desc`
   - `GET /api/v1/stocks/economic-calendar?date=2026-11-25`
   - `GET /api/v1/stocks/dividends?sort=annualizedYieldPct,desc`
   - `GET /api/v1/stocks/insiders` e `GET /api/v1/stocks/funds`
   - `GET /api/v1/stocks/status`
3. **Resultados esperados (obrigatórios para aprovação)**:
   - **Zero HTTP `500`** em qualquer um dos 20 endpoints `/api/v1/stocks/**`.
   - **Resilience4j `CircuitBreaker`** de `yahooFinance` e `nasdaqCalendar` transita limpo para estado **`OPEN`** após `minimumNumberOfCalls` sem retries cegos em `403` e respeitando `Retry-After` em `429`.
   - **Failover ativado automaticamente**: Finnhub Free assume a rotação priorizada de cotações (`<= 60 req/min`), FRED supre séries macro e calendário EUA (`<= 120 req/min`), e SEC EDGAR mantém fundamentalistas/filings íntegros.
   - **Stale-while-revalidate isolado**: para subvisões/ativos servidos a partir do último snapshot válido em PostgreSQL/Caffeine, o payload retorna HTTP `200` com `freshness.stale: true`, `freshness.status: "STALE"` ou `"DEGRADED"`, `freshness.lastValidAsOfUtc` preservado intacto e selo visual isolado de defasagem apenas na subvisão afetada (enquanto `INSIDERS` e `FUNDS`, supridos por SEC EDGAR, permanecem `status: "FRESH"`, `stale: false`).

---

## 3. Verificação Automatizada (Pirâmide de Testes, Segurança OWASP e Arquitetura)

### 3.1 Testes Backend (Unitários `BigDecimal`, Integração Testcontainers PG18/TimescaleDB, Segurança & Arquitetura)
```powershell
cd backend

# Testes unitários de domínio (score 0-100, reação pós-balanço inversa, calendário NYSE/DST, fallback determinístico, guardrails)
.\mvnw.cmd test -Dtest="com.cryptostocks.stocks.domain.**.*Test"

# Testes de integração real com Testcontainers (PostgreSQL 18 + TimescaleDB 2.31.2 + Flyway V040..V046 + NULLS LAST + hypertable)
.\mvnw.cmd test -Dtest="com.cryptostocks.stocks.adapter.out.persistence.**.*IT"

# Testes de contrato REST, headers OWASP ASVS L2, Bucket4j 429, SQLi sort allowlist, failover 403/429 Yahoo/Nasdaq, XXE/SSRF e RFC 9457
.\mvnw.cmd test -Dtest="com.cryptostocks.stocks.adapter.in.web.**.*Test,com.cryptostocks.stocks.adapter.out.marketdata.**.*Test,com.cryptostocks.stocks.adapter.out.marketdata.**.*IT"

# Verificação arquitetural Spring Modulith + ArchUnit (fronteiras de módulo, pureza do domínio, zero @Autowired em campos)
.\mvnw.cmd test -Dtest="com.cryptostocks.ArchitectureModularityTest"
```

### 3.2 Verificações de Segurança Esperadas nos Testes Automatizados
- **Headers OWASP**: toda resposta sob `/api/v1/stocks/**` contém `Content-Security-Policy` estrito, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy` e `Permissions-Policy`.
- **Rate Limiting (Bucket4j)**: 4ª requisição consecutiva em `< 1 min` para lookup sob demanda inédito (`GET /api/v1/stocks/tickers/SEARCH_COLD_TICKER`) retorna HTTP `429` com `Content-Type: application/problem+json`, `code: "RATE_LIMIT_EXCEEDED"` e header `Retry-After`.
- **Anti-SQLi**: passar `sort=price_usd;DROP TABLE st_stock_instrument,asc` retorna HTTP `400`/`422` RFC 9457 (`INVALID_SORT_FIELD`) sem atingir o PostgreSQL.
- **Anti-SSRF e Anti-XXE**: tentativas de redirecionamento externo ou payload XML SEC EDGAR (`Form 4` / `13F-HR` / `N-PORT` / `8-K` Atom) contendo `<!DOCTYPE ... <!ENTITY xxe SYSTEM "file:///etc/passwd">>` são rejeitadas imediatamente pelo `OutboundUrlValidator` / parser XML endurecido.
- **Zero Chamadas Duplicadas**: teste de integração inter-módulos comprova que `StocksQuotePort` (`001`) e `UsStocksMarketDataPort` (`005`/`006`) leem exclusivamente de `st_*`/Caffeine sem acionar clientes HTTP externos.

### 3.3 Testes Frontend, Tipagem Estrita e Supply Chain (CVEs & SBOM)
```powershell
# Frontend: TypeScript strict (zero any), Vitest + Testing Library (13 subvisões, limite 3 ações, aviso 13F, — para N/A)
cd frontend
npx tsc --noEmit
npm run test -- src/features/stocks
npm audit --audit-level=high

# Backend Supply Chain: OWASP Dependency-Check (falha se CVSS >= 7.0) + SBOM CycloneDX
cd ..\backend
.\mvnw.cmd org.owasp:dependency-check-maven:check org.cyclonedx:cyclonedx-maven-plugin:makeAggregateBom
```
