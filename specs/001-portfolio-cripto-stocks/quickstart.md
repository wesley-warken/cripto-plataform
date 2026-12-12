# Guia de Validação Rápida (Quickstart): Portfólio de Criptomoedas e Ações Americanas

**Feature**: `001-portfolio-cripto-stocks`  
**Contratos de Referência**: [openapi.yaml](contracts/openapi.yaml) | [modulith-api.md](contracts/modulith-api.md) | [data-model.md](data-model.md) | [research.md](research.md)

> Este guia documenta os pré-requisitos, comandos executáveis e cenários ponta a ponta que comprovam o funcionamento, a precisão financeira `BigDecimal`, a idempotência transacional (`Idempotency-Key`), o isolamento de segurança OWASP ASVS Nível 2 e a conformidade arquitetural da Feature 001.

---

## 1. Pré-requisitos de Ambiente

- **Java**: Eclipse Temurin **25 LTS** (`java -version`)
- **Node.js**: **22 LTS+** e npm (para Frontend React 19.3.1 + Vite 8.4.0 + TypeScript 7.0.2)
- **Docker**: Docker Engine / Docker Desktop em execução (para PostgreSQL 18 + TimescaleDB 2.31.2 e Testcontainers 2.0.5)
- **Variáveis de Ambiente**: Copiar `infra/.env.example` para `infra/.env` (sem chaves pagas; chaves gratuitas opcionais como `FINNHUB_API_KEY` e `COINGECKO_API_KEY` são injetadas apenas via ambiente e nunca versionadas no Git)

---

## 2. Inicialização Local da Infraestrutura e Aplicação

```powershell
# 1. Subir PostgreSQL 18 + TimescaleDB 2.31.2 (com role não-superuser app_user e extensões)
docker compose -f infra/docker-compose.yml up -d timescaledb

# 2. Executar o backend Spring Boot 4.1.3 (aplica automaticamente Flyway V001..V017 e valida ddl-auto=validate)
cd backend
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev

# 3. Em outro terminal, iniciar o frontend React 19.3 + Vite 8.4 + Tailwind 4.3
cd frontend
npm ci
npm run dev
```

**Verificação de Saúde Inicial**:
- `GET http://localhost:8080/actuator/health` → retorna `200 OK` com `{"status":"UP"}` (sem `details`/`components` expostos).
- `GET http://localhost:8080/actuator/env` e `GET http://localhost:8080/actuator/heapdump` → retornam `403`/`404` (bloqueados por padrão).
- Acessar `http://localhost:5173` → abre diretamente no módulo **Portfólio** em modo **Cripto**, moeda padrão **`USD`**, sem tela de login, com aviso informativo não-consultivo visível e barra de atualização automática contando de `60s` a `0s`.

---

## 3. Execução da Pirâmide de Testes Automatizados e Supply Chain

```powershell
# Backend: Unitários BigDecimal + Arquiteturais (Modulith/ArchUnit) + Integração Testcontainers (PG18/TimescaleDB + RLS + Idempotência) + Contrato/Segurança MockMvc
cd backend
.\mvnw.cmd verify -Dtest="*Portfolio*,ArchitectureModularityTest"

# Frontend: Tipagem estrita TypeScript 7 (zero any) + Testes Vitest/Testing Library
cd frontend
npx tsc --noEmit
npm run test -- src/features/portfolio

# Supply Chain / SCA e SBOM (CI)
cd backend
.\mvnw.cmd org.owasp:dependency-check-maven:check org.cyclonedx:cyclonedx-maven-plugin:makeAggregateBom
cd ..\frontend
npm audit --audit-level=high
```

**Critérios de Aprovação dos Testes Automatizados**:
- `ArchitectureModularityTest`: `ApplicationModules.verify()` passa com 0 violações de fronteira; ArchUnit `1.5.1` confirma 0 imports Spring/JPA/Jackson em `portfolio.domain`, 0 `@Entity` nos controllers e 0 campos `double`/`float` em `domain`/`application`.
- `PositionCalculatorTest`: comprova aritmética exata `BigDecimal` com dedução de taxa, frações até 8 casas decimais (`0.00000001`), Custo Médio Proporcional em retiradas parciais e invariante `Saldo Atual = Total de Aportes + Lucro/Prejuízo` em `USD`, `BRL` e `EUR`.
- `PortfolioRlsIntegrationTest` (Testcontainers `2.0.5` + `timescale/timescaledb:2.31.2-pg18`): confirma execução limpa de `V010`–`V017` (além de `V006` `sh_user_favorites` do núcleo `shared`), aplicação real de `FORCE ROW LEVEL SECURITY` sob `app_user` nas **7 tabelas `pf_*`** (incluindo `pf_idempotency_record`: uma consulta com outro `app.current_owner_id` retorna 0 registros do titular padrão) e hipertabela `pf_profitability_snapshots`.

---

## 4. Cenários Executáveis de Validação Ponta a Ponta (US1 – US4, Segurança & Idempotência)

### Cenário V1 — US1: Aporte Manual com Taxa, Consolidação, Edição e Custo Médio Proporcional
1. **Criar carteira**: `POST http://localhost:8080/api/v1/portfolio/wallets` com cabeçalho obrigatório `Idempotency-Key: <uuid-v4>` e corpo `{"name": "Pessoal"}` → esperar `201 Created`.
2. **Buscar Bitcoin em Cripto**: `GET http://localhost:8080/api/v1/portfolio/assets/search?assetClass=CRYPTO&currency=USD&query=BTC` → esperar `200 OK` com `assetId` de `BTC` e `currentPrice` pré-preenchido (string decimal exata).
3. **Registrar 1o aporte retroativo com taxa**: `POST http://localhost:8080/api/v1/portfolio/contributions` com `Idempotency-Key: <uuid-v4>`, `grossAmount: "1000.00"`, `feeAmount: "10.00"`, `unitPrice: "50000.00"`, `operationDate: "2026-01-10"`, `currency: "USD"`.
   - **Esperado**: `201 Created`; `netInvestedAmount == "990.00000000"`, `netQuantity == "0.01980000"`.
4. **Registrar 2o aporte**: mesmo ativo, nova chave `Idempotency-Key`, outra data/preço (`grossAmount: "1000.00"`, `feeAmount: "0"`, `unitPrice: "60000.00"`).
   - **Esperado**: `GET http://localhost:8080/api/v1/portfolio/overview?assetClass=CRYPTO&currency=USD` retorna **1 única linha** para `BTC` com quantidade somada, preço médio ponderado atualizado e igualdade exata `header.currentBalance == header.totalContributed + header.profitLossAmount`.
5. **Registrar retirada parcial**: consultar `GET http://localhost:8080/api/v1/portfolio/assets/held?assetClass=CRYPTO&currency=USD` (confirmar que apenas `BTC` aparece) e enviar `POST http://localhost:8080/api/v1/portfolio/withdrawals` com `Idempotency-Key: <uuid-v4>` vendendo metade da quantidade disponível.
   - **Esperado**: `201 Created`; `weightedAveragePrice` permanece **inalterado**; `totalContributed` reduzido em `quantidade vendida × preço médio`; retirada listada no extrato `GET http://localhost:8080/api/v1/portfolio/positions/{assetId}/ledger`.
6. **Bloqueios de validação (`FR-005`, `FR-008`, `FR-010`)**:
   - Aporte com `feeAmount >= grossAmount`, `unitPrice <= "0"` ou `operationDate` futura → esperar `422` (`application/problem+json`, `code: "VALIDATION_ERROR"`).
   - Retirada com quantidade superior ao saldo disponível ou de ativo não detido → esperar `422` (`code: "INSUFFICIENT_BALANCE"`).
   - Tentativa de excluir lote de aporte cuja remoção tornaria o saldo líquido negativo frente à retirada registrada → esperar `422` (`code: "BUSINESS_RULE_VIOLATION"`), preservando saldos intactos.

### Cenário V2 — US2: Segregação Cripto vs. Ações EUA, Multi-Carteiras e Exclusão Não-Destrutiva
1. Com posições ativas em `CRYPTO`, chamar `GET http://localhost:8080/api/v1/portfolio/overview?assetClass=US_STOCK&currency=USD`.
   - **Esperado**: `positions: []`, `header` totalmente zerado (`"0.00"`) — zero mistura com Cripto.
2. Buscar ação americana (`GET http://localhost:8080/api/v1/portfolio/assets/search?assetClass=US_STOCK&query=TSLA`) → lista exclusivamente ações EUA com cotação pré-preenchida. Cadastrar aporte em `POST http://localhost:8080/api/v1/portfolio/contributions` (com `Idempotency-Key`) usando a carteira `Pessoal` já criada.
3. Criar segunda carteira (`Carteira Cliente 1`) via `POST http://localhost:8080/api/v1/portfolio/wallets` (com `Idempotency-Key`), editar um lote de `BTC` reatribuindo para `Carteira Cliente 1` (`PUT http://localhost:8080/api/v1/portfolio/contributions/{lotId}`) e filtrar o Portfólio apenas por `Carteira Cliente 1` (`GET http://localhost:8080/api/v1/portfolio/overview?assetClass=CRYPTO&walletIds={idCliente1}&includeUnassigned=false`).
   - **Esperado**: KPIs, `Panorama Geral`, `GET /api/v1/portfolio/allocation` e `GET /api/v1/portfolio/profitability` refletem exclusivamente a carteira filtrada. Tentar salvar filtro via `PUT /api/v1/portfolio/preferences` com `selectedWalletIds: []` e `includeUnassignedWallet: false` → `422`.
4. **Exclusão não-destrutiva + Retirada de `Sem Carteira`**: executar `DELETE http://localhost:8080/api/v1/portfolio/wallets/{idCliente1}`.
   - **Esperado**: `200 OK` com `targetClassification: "Sem Carteira"` e contagem de lotes/retiradas preservados; saldo consolidado de `BTC` permanece inalterado; `GET http://localhost:8080/api/v1/portfolio/assets/held` exibe bucket `walletId: null` (`"Sem Carteira"`); registrar retirada total via `POST http://localhost:8080/api/v1/portfolio/withdrawals` (com `Idempotency-Key` e `walletId: null`) zera a posição e move o ativo para `GET http://localhost:8080/api/v1/portfolio/positions/closed` preservando seu extrato completo.
5. **Capacidade ilimitada**: cadastrar `> 10` ativos distintos e `> 5` carteiras entre Cripto e Ações EUA e recarregar a aplicação → 0 bloqueios quantitativos e 100% persistidos no PostgreSQL.

### Cenário V3 — US3: Privacidade em Duas Camadas, Anotações Independentes, Multimoeda e Ciclo de 60s
1. Com 3 ativos (`BTC`, `ETH`, `AAVE`), marcar `BTC` e `ETH` como ocultáveis (`PUT http://localhost:8080/api/v1/portfolio/assets/{id}/privacy` com `hideable: true`) e manter `AAVE` como `hideable: false`.
2. Ativar o olho mestre (`PUT http://localhost:8080/api/v1/portfolio/privacy/master` com `enabled: true`) e chamar `GET http://localhost:8080/api/v1/portfolio/overview?assetClass=CRYPTO&currency=USD` e `GET http://localhost:8080/api/v1/portfolio/allocation?assetClass=CRYPTO&currency=USD`.
   - **Esperado**: `positions` contém **apenas `AAVE`** (`hiddenAssetCount: 2`, `privacyActive: true`), `header` soma exclusivamente `AAVE`, e `GET /api/v1/portfolio/allocation` soma `100.00%` sobre `AAVE` (impedindo dedução dos ocultos). Desativar o olho mestre → `BTC`, `ETH` e totais consolidados reaparecem integralmente.
3. Salvar nota do ativo (`PUT http://localhost:8080/api/v1/portfolio/assets/{btcId}/note`) e nota de um lote específico (`PATCH http://localhost:8080/api/v1/portfolio/contributions/{lotId}/note`), editar uma e remover a outra → confirmar independência absoluta entre ambas.
4. Alternar `currency=USD` → `BRL` → `EUR` em `GET http://localhost:8080/api/v1/portfolio/overview`:
   - **Esperado**: todos os valores monetários convertem consistentemente pela taxa vigente mantendo `Saldo Atual = Total de Aportes + Lucro/Prejuízo`, enquanto `profitLossPct` e `allocation[].weightPct` permanecem **100% idênticos**.
5. Na UI, aguardar a barra superior completar `60s → 0s` → confirmar disparo automático de atualização (`GET /api/v1/portfolio/overview` / `GET /api/v1/portfolio/quotes/snapshot`) sem reload de página e reinício imediato da contagem de 60s. Simular indisponibilidade temporária da fonte de cotação → confirmar preservação do último saldo válido com `stale: true` e timestamp `quotesAsOf`.

### Cenário V4 — US4: Favoritos Segregados, Alocação 100%, Rentabilidade Histórica e Sentimento Cripto
1. Favoritar `BTC` (`CRYPTO`) e `AAPL` (`US_STOCK`) via `PUT http://localhost:8080/api/v1/portfolio/favorites/{assetId}`:
   - **Esperado**: `GET http://localhost:8080/api/v1/portfolio/favorites?assetClass=CRYPTO` retorna apenas `BTC` (delegado via `com.cryptostocks.shared.port.FavoritePort` em `sh_user_favorites` + `FavoriteToggledEvent`, refletindo imediatamente no `002-radar` sem ciclo de módulos); `GET http://localhost:8080/api/v1/portfolio/favorites?assetClass=US_STOCK` retorna apenas `AAPL`.
2. Consultar `GET http://localhost:8080/api/v1/portfolio/allocation?assetClass=CRYPTO` → confirmar soma exata `totalWeightPct == "100.00"`.
3. Consultar `GET http://localhost:8080/api/v1/portfolio/profitability?assetClass=CRYPTO&granularity=WEEKLY|MONTHLY|YEARLY` e com `&assetId={btcId}`:
   - **Esperado**: para portfólio com primeiro aporte há 5 dias em `YEARLY`, retorna `truncatedToFirstContribution: true` iniciando na data real do primeiro aporte sem erro. Na UI, abrir `Visualização Expandida` e pressionar `ESC` (ou botão de retorno) → restaura layout padrão preservando filtros.
4. Adicionar criptoativo principal (`BTC`) e moeda de baixa capitalização (`rank > 2000`) e consultar `GET http://localhost:8080/api/v1/portfolio/sentiment?assetClass=CRYPTO`:
   - **Esperado**: `200 OK`, `applicable: true`, `BTC` com pontuação numérica informativa + `disclaimer` não-consultivo, moeda low-cap omitida sem erro (`omittedLowCapCount >= 1`). Repetir com `assetClass=US_STOCK` → `applicable: false`, `items: []`.

### Cenário V5 — Hardening OWASP ASVS Nível 2 (Headers, XSS, SQLi, Rate Limit e RFC 9457)
1. **Cabeçalhos de Segurança**: inspecionar resposta HTTP de `GET http://localhost:8080/api/v1/portfolio/overview?assetClass=CRYPTO` → verificar `Content-Security-Policy` (sem `unsafe-inline` em `script-src`), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer` e `Permissions-Policy`.
2. **XSS em Carteira e Notas**: enviar `<script>alert(1)</script>Meta 100K` em `name` de carteira (`POST /api/v1/portfolio/wallets` com `Idempotency-Key`) ou `note` → resposta e banco armazenam apenas texto puro neutralizado (`Meta 100K`), sem tags executáveis e sem execução no React.
3. **Anti-SQLi em Ordenação**: chamar `GET http://localhost:8080/api/v1/portfolio/overview?assetClass=CRYPTO&sort=currentBalance;DROP TABLE pf_wallets` → rejeitado com `400 Bad Request` (`application/problem+json`, `code: "VALIDATION_ERROR"`), sem stack trace nem SQL no corpo.
4. **Bucket4j Rate Limiting**: disparar `> 30 req/min` em `POST http://localhost:8080/api/v1/portfolio/wallets` (com `Idempotency-Key` distinto por requisição) → requisições excedentes retornam `429 Too Many Requests` em RFC 9457 (`code: "RATE_LIMIT_EXCEEDED"`) com cabeçalho `Retry-After`.

### Cenário V6 — Idempotência Financeira (`Idempotency-Key`: Replay Idêntico e Conflito de Hash SHA-256)
Executar no PowerShell contra `http://localhost:8080` para validar proteção contra duplo envio em `POST /api/v1/portfolio/contributions` (o mesmo comportamento aplica-se a `POST /api/v1/portfolio/withdrawals` e `POST /api/v1/portfolio/wallets`):

```powershell
$baseUrl = "http://localhost:8080"
$idemKey = [guid]::NewGuid().ToString()
$btcAssetId = "<UUID-CANONICO-DO-BTC>"
$walletId = "<UUID-DA-CARTEIRA-PESSOAL>"

$payloadOriginal = @{
  assetId       = $btcAssetId
  assetClass    = "CRYPTO"
  walletId      = $walletId
  operationDate = "2026-01-15"
  currency      = "USD"
  unitPrice     = "50000.00"
  grossAmount   = "1000.00"
  feeAmount     = "10.00"
  note          = "Teste idempotencia"
} | ConvertTo-Json

# 1. Primeira submissão -> 201 Created (persiste lote + registro em pf_idempotency_record)
$r1 = Invoke-WebRequest -Method Post -Uri "$baseUrl/api/v1/portfolio/contributions" `
  -Headers @{ "Idempotency-Key" = $idemKey; "Content-Type" = "application/json" } `
  -Body $payloadOriginal
$r1.StatusCode   # Esperado: 201
$lot1 = $r1.Content | ConvertFrom-Json

# 2. Double-submit replay (mesma Idempotency-Key + payload idêntico) -> 200/201 com MESMO id e corpo
$r2 = Invoke-WebRequest -Method Post -Uri "$baseUrl/api/v1/portfolio/contributions" `
  -Headers @{ "Idempotency-Key" = $idemKey; "Content-Type" = "application/json" } `
  -Body $payloadOriginal
$r2.StatusCode   # Esperado: 200 (ou 201) — replay idempotente sem duplicar lote no ledger
$lot2 = $r2.Content | ConvertFrom-Json
Assert-Eq $lot1.id $lot2.id  # Mesmo UUID; GET /api/v1/portfolio/positions/$btcAssetId/ledger mostra apenas 1 lote

# 3. Payload divergente com a MESMA Idempotency-Key -> 409 Conflict (IDEMPOTENCY_CONFLICT)
$payloadDivergente = ($payloadOriginal -replace '"1000.00"', '"2000.00"')
try {
  Invoke-WebRequest -Method Post -Uri "$baseUrl/api/v1/portfolio/contributions" `
    -Headers @{ "Idempotency-Key" = $idemKey; "Content-Type" = "application/json" } `
    -Body $payloadDivergente -ErrorAction Stop
} catch {
  $status = $_.Exception.Response.StatusCode.value__   # Esperado: 409
  $problem = ($_.ErrorDetails.Message | ConvertFrom-Json)
  # Esperado: Content-Type application/problem+json, $status == 409, $problem.code == "IDEMPOTENCY_CONFLICT"
}

# 4. Ausência de cabeçalho Idempotency-Key -> 400 Bad Request (VALIDATION_ERROR)
try {
  Invoke-WebRequest -Method Post -Uri "$baseUrl/api/v1/portfolio/contributions" `
    -Headers @{ "Content-Type" = "application/json" } `
    -Body $payloadOriginal -ErrorAction Stop
} catch {
  $status = $_.Exception.Response.StatusCode.value__   # Esperado: 400
  # Esperado: RFC 9457 ProblemDetail com code == "VALIDATION_ERROR"
}
```

- **Critério de Aprovação V6**:
  - `r1` cria exatamente 1 registro em `pf_contributions` e 1 registro em `pf_idempotency_record` (com `request_payload_sha256` em hex de 64 chars e `expires_at_utc = created_at_utc + 24h`).
  - `r2` retorna o mesmo `id` e payload JSON idêntico sem incrementar a contagem de lotes nem alterar saldos no `Panorama Geral`.
  - A chamada #3 com payload divergente retorna `409 Conflict` (`application/problem+json`, `code: "IDEMPOTENCY_CONFLICT"`, contendo `type`, `title`, `status`, `detail`, `code`, `timestamp`, `traceId`) e preserva intacto o lote original.
  - A chamada #4 sem cabeçalho `Idempotency-Key` (ou com valor não-UUID) é rejeitada com `400 Bad Request` (`code: "VALIDATION_ERROR"`).
  - Repetir o mesmo teste para `POST /api/v1/portfolio/withdrawals` e `POST /api/v1/portfolio/wallets` confirma idempotência uniforme em todas as mutações financeiras de criação.
