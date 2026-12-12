# Guia de Validação Rápida (Quickstart): Radar Monitor e Alertas Personalizados

**Feature**: `003-monitor-alertas` | **Módulo**: `com.cryptostocks.monitor`  
**Referências**: [spec.md](./spec.md) · [data-model.md](./data-model.md) · [contracts/openapi.yaml](./contracts/openapi.yaml) · [contracts/modulith-api.md](./contracts/modulith-api.md)

> Este guia documenta os cenários executáveis de verificação ponta a ponta, comandos de validação automatizada e resultados esperados para aprovar `003-monitor-alertas` contra `US1`–`US4`, `FR-001`–`FR-019`, `SC-001`–`SC-007` e os Portões Constitucionais `G1`–`G8`. Detalhes de implementação pertencem à etapa `/speckit-tasks` e ao código-fonte.

---

## 1. Pré-requisitos e Inicialização do Ambiente Local

- **Ferramentas**: Docker Desktop / Engine (para `timescale/timescaledb:2.31.2-pg18` e Testcontainers `2.0.5`), JDK **25 LTS** (Temurin), Node.js **22+ LTS** (`npm`).
- **Infraestrutura local (PostgreSQL 18 + TimescaleDB 2.31.2)**:
  ```powershell
  docker compose -f infra/docker-compose.yml up -d timescaledb
  ```
- **Backend Spring Boot 4.1.3** (executa automaticamente Flyway `V001`–`V009`, `V020`–`V029` e `V030`–`V035`, com 4 slots livres `V036`–`V039` e política pós-faixa `V039_1__...`, populando os 13 presets curados em `mn_preset_filter` e habilitando RLS para `app_user`):
  ```powershell
  cd backend
  .\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
  ```
- **Frontend React 19.3.1 + Vite 8.4.0**:
  ```powershell
  cd frontend
  npm ci
  npm run dev
  ```
- **Verificação rápida de saúde** (Actuator restrito somente a `health`):
  ```powershell
  curl.exe -s http://localhost:8080/actuator/health
  ```
  - **Resultado esperado**: `{"status":"UP"}` sem exposição de `env`, `beans` ou `heapdump` (`403`/`404` nestas rotas).

---

## 2. Cenários de Validação Funcional Ponta a Ponta (US1–US4)

### Cenário V1 — Feeds `Real Time` vs. `Business`, Ciclo de 5 Minutos, Destaque Discreto, Som 1-Clique e Estado Vazio (US1, FR-001–FR-005, FR-019, SC-001)

1. Acesse **Radar → Indicadores → Monitor** (`http://localhost:5173/monitor`, sub-aba #1 no shell unificado `IndicadoresLayout` com botão `Tela cheia`) e confirme via `GET /api/v1/monitor/preferences` que o alerta sonoro inicia **desligado** (`soundAlertEnabled: false`).
2. Selecione um preset ativo (ex.: `Golden Cross 1h` ou `Alta Explosiva`) no modo **Real Time** (`GET /api/v1/monitor/feed?mode=REAL_TIME`).
   - **Esperado**: eventos ordenados do mais recente para o mais antigo exibindo ativo (nome, símbolo e `Rank`), identidade visual do filtro (ícone, cor, nome), horário exato convertido para fuso local (`America/Sao_Paulo`, ex.: `15:53`) e tempo relativo (`há 3 minutos`) atualizando automaticamente sem reload.
3. Dispare um novo ciclo do Radar (ou aguarde o ciclo de 5 min):
   - **Esperado**: `RadarCycleCompletedEvent` é consumido sem nenhuma chamada HTTP externa originada pelo módulo `monitor`; novos eventos aparecem no topo com destaque visual discreto (`Novo`); ao ligar o botão de som em 1 clique (`PUT /api/v1/monitor/preferences` com `soundAlertEnabled: true`), novos disparos emitem sinal sonoro suave via Web Audio API.
4. Alterne para o modo **Business** (`mode=BUSINESS`):
   - **Esperado**: seleção de filtros é preservada integralmente; apenas ativos cujas condições permanecem verdadeiras são listados. Quando um ativo deixa de atender o critério no ciclo seguinte, ele é removido automaticamente do modo `Business` enquanto o evento histórico de disparo permanece na linha do tempo do modo `Real Time`.
5. Aplique uma combinação restritiva sem correspondências momentâneas (ex.: `Possível Fundo` com `> US$ 1 bilhão`):
   - **Esperado**: exibe estado vazio informativo claro com atalho para ajustar filtros ou alternar de modo, sem mensagem de erro.

### Cenário V2 — Seletor em Duas Abas, Multi-Filtro (União) e Falha Isolada nos Detalhes do Filtro (US2, FR-006–FR-009, SC-002, SC-005)

1. Abra o seletor de filtros e verifique as duas abas distintas (**Pré-definidos** e **Customizados**) via `GET /api/v1/monitor/filters/presets` e `GET /api/v1/monitor/filters/custom`.
   - **Esperado**: os **13 presets curados** aparecem organizados nos três perfis (`Day Trade 1h`, `Swing Trade 4h`, `Position Trade Diário/Semanal`), incluindo `Possível Fundo` (`RSI Médio <= 32` e `Capitalização > US$ 1 bilhão`) e `Possível Fundo Semanal`.
2. Habilite múltiplos filtros simultaneamente (ex.: `Death Cross 1h`, `Mudança de Tendência Baixa 1h` e `Queda de 1h`) e consulte `GET /api/v1/monitor/feed`.
   - **Esperado**: resposta em `< 3s` trazendo a união (`OR`) dos filtros habilitados; se um ativo acionar dois filtros, ambas as linhas distintas permanecem visíveis identificando cada filtro acionado. Acione **Limpar seleção** em 1 clique e confirme limpeza imediata.
3. **Teste de falha isolada de detalhes (`Bullish Supremo`)**: intercepte ou simule erro HTTP `503` (`code: FILTER_DETAILS_UNAVAILABLE`) exclusivamente em `GET /api/v1/monitor/filters/{bullishSupremoId}/details` mantendo os demais endpoints saudáveis.
   - **Esperado**: apenas o card/popover de detalhes de `Bullish Supremo` exibe aviso amigável com botão **Tentar novamente**; o filtro NÃO é desmarcado e o feed continua operando com 100% dos demais filtros selecionados. Remova a falha simulada e clique em **Tentar novamente** → a descrição técnica e cuidados de risco carregam normalmente.

### Cenário V3 — Preservação de Stablecoins (*Risk-Off*) e Gráfico Rápido em `USD` Não-Consultivo (US1, FR-015–FR-017, SC-006, Gate G8)

1. Injete em teste de integração um snapshot de queda ampla no qual `USDT`, `USDC` ou `PYUSD` satisfaçam um alerta altista (ex.: `Mudança de Tendência Alta 1h` ou alerta customizado `PRICE_MOVEMENT 1h >= 0.05%`).
   - **Esperado**: `USDT`/`USDC`/`PYUSD` aparecem normalmente em `Real Time` e `Business` com `isStablecoin: true` e marcador informativo de *risk-off*, **sem supressão**.
2. Clique no ícone de **inspeção rápida de gráfico** em uma linha de alerta (ex.: um token de menor liquidez ou `SOL`):
   - **Esperado**: abre `QuickChartModal` consumindo `GET /api/v1/monitor/assets/{symbol}/quick-chart` na moeda **`USD`** (padrão de `CurrencyPreferencePort`, sem redirecionar para `BRL`), renderizando **Preço**, **Volume** e **RSI** em múltiplos painéis (TradingView Lightweight Charts v5) com seletor `30m`, `1h`, `4h`, `1d`, `1w` e aviso explícito de caráter **estritamente informativo** (sem recomendação de compra/venda). Pressione `ESC` ou **Fechar** → retorna exatamente ao feed com modo e filtros preservados.

### Cenário V4 — Construtor de Alertas Customizados, Bloqueio de Contradições Lógicas e Reavaliação Imediata (US3, FR-010–FR-014, SC-003, SC-004)

1. Clique em `+` (**Visualizar e cadastrar alertas**), verifique `GET /api/v1/monitor/filters/builder-schema` e alterne o indicador no formulário:
   - **Esperado**: ao selecionar `Capitalização de Mercado`, o campo de tempo gráfico desaparece e exibe comparação monetária em USD; ao selecionar `Tendência`, exibe tempos gráficos (`1h`, `4h`, `1d`, `1w`), horizontes (`Curto`, `Médio`, `Longo Prazo`) e 5 estados.
2. **Matriz de bloqueio obrigatório (deve retornar HTTP `400` ou `422` RFC 9457 `ProblemDetail` sem gravar no banco)**:
   - Nome em branco, ícone/cor ausentes ou zero condições → `400` `code: VALIDATION_ERROR`.
   - `RSI 4h > 70` **E** `RSI 4h < 30` → `422` `code: LOGICAL_CONTRADICTION` indicando as condições conflitantes.
   - `RSI 4h = SOBRECOMPRADO` **E** `RSI 4h <= 50` → `422` `code: LOGICAL_CONTRADICTION`.
   - `Capitalização de Mercado > US$ 1.000.000.000` **E** `< US$ 500.000.000` → `422` `code: LOGICAL_CONTRADICTION`.
   - `Tendência Diário Curto Prazo = ALTA_FORTE` **E** `= BAIXA_FORTE` → `422` `code: LOGICAL_CONTRADICTION`.
   - `Capitalização de Mercado` com `timeframe: "4h"` preenchido → `400` `code: VALIDATION_ERROR`.
3. Crie um alerta válido (`Nome: "Setup Pullback 4h"`, ícone, cor, descrição e `Tendência Diário Curto Prazo = ALTA_FORTE` **E** `RSI 4h = OVERSOLD`) enviando `Idempotency-Key: <uuid>`:
   - **Esperado**: HTTP `201 Created`; alerta aparece **exclusivamente** na aba **Customizados** (mesmo se receber nome idêntico ao de um preset como `"Alta Explosiva"`), nunca em **Pré-definidos**; avaliação imediata popula `Business` contra o último snapshot sem chamadas externas.
4. Edite as regras de um alerta selecionado no Monitor (`PUT /api/v1/monitor/filters/custom/{id}`):
   - **Esperado**: HTTP `200 OK` e reavaliação imediata do feed segundo os novos critérios.
5. Exclua um alerta selecionado (`DELETE /api/v1/monitor/filters/custom/{id}`) após confirmação explícita na UI:
   - **Esperado**: HTTP `204 No Content`; alerta é removido permanentemente de `Customizados` e retirado de `selectedFilterIds`, preservando intactos todos os demais filtros marcados.

### Cenário V5 — Persistência Entre Visitas e Retentativa Idempotente sem Duplicatas (US4, FR-018, SC-007)

1. Recarregue completamente o navegador (ou feche e reabra em nova aba limpa sem `localStorage` local) após criar alertas e salvar preferências:
   - **Esperado**: alertas customizados, modo ativo (`Real Time`/`Business`), seleção de filtros e preferência de som são restaurados fielmente do PostgreSQL.
2. **Teste de idempotência contra falha temporária de rede**: envie duas vezes a mesma requisição `POST /api/v1/monitor/filters/custom` com o mesmo cabeçalho `Idempotency-Key` e mesmo corpo JSON (simulando timeout de resposta na primeira tentativa após commit no banco).
   - **Esperado**: ambas retornam o mesmo recurso/ID (`201`) e a consulta `GET /api/v1/monitor/filters/custom` comprova **exatamente 1 registro** criado (zero duplicatas). Enviar a mesma `Idempotency-Key` com payload diferente retorna `409 Conflict` (`code: IDEMPOTENCY_CONFLICT`).

---

## 3. Comandos de Verificação Automatizada (Pirâmide Completa & Gates G1–G8)

### 3.1 Backend — Unitários, Integração Real (Testcontainers PG18/TimescaleDB), Segurança e Arquitetura

```powershell
cd backend

# 1. Testes unitários de domínio puro (BigDecimal, AND evaluator, RuleContradictionDetector, transição Real Time/Business)
.\mvnw.cmd test -Dtest="*Monitor*UnitTest,RuleContradictionDetectorTest,AlertRuleEvaluatorTest,AlertTransitionReconcilerTest"

# 2. Testes arquiteturais Spring Modulith (ApplicationModules.verify) e ArchUnit (pureza hexagonal, zero HTTP em monitor, zero double/float)
.\mvnw.cmd test -Dtest="ArchitectureModularityTest,MonitorArchitectureTest"

# 3. Testes de integração real com Testcontainers (timescale/timescaledb:2.31.2-pg18 + Flyway V030..V035 + RLS + Event Publication Registry)
.\mvnw.cmd test -Dtest="*Monitor*IntegrationTest,MonitorRlsIsolationIT,MonitorEventListenerIT"

# 4. Testes de contrato REST e segurança OWASP ASVS (headers CSP/nosniff/DENY, sanitização XSS em Name/Description, RFC 9457, Bucket4j 429, Idempotency-Key)
.\mvnw.cmd test -Dtest="*Monitor*WebSecurityTest,CustomAlertControllerSecurityTest"

# 5. Verificação de Supply Chain (CVEs OWASP Dependency-Check + geração de SBOM CycloneDX)
.\mvnw.cmd org.owasp:dependency-check-maven:check org.cyclonedx:cyclonedx-maven-plugin:makeAggregateBom
```

### 3.2 Verificações Específicas de Segurança (OWASP XSS, Headers e Isolamento RLS)

- **Sanitização XSS em `name` e `description`**: enviar `<script>alert(1)</script>Setup <img src=x onerror=alert(1)>` no `POST /api/v1/monitor/filters/custom` deve persistir e retornar estritamente texto puro sanitizado (`Setup`), sem tags HTML nem caracteres de controle.
- **Cabeçalhos HTTP obrigatórios**: toda resposta de `/api/v1/monitor/**` deve conter `Content-Security-Policy` (sem `unsafe-inline`/`unsafe-eval` em scripts), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy` e `Permissions-Policy`.
- **Isolamento RLS (`MonitorRlsIsolationIT`)**: autenticar/executar transação como `app_user` com `owner_id = A`, criar alerta customizado, trocar contexto para `owner_id = B` e confirmar que `SELECT`/`UPDATE`/`DELETE` sobre o alerta de `A` retornam zero linhas (`404`), enquanto os presets em `mn_preset_filter` permanecem legíveis por ambos e protegidos contra escrita (`permission denied`).
- **Rate Limiting (`Bucket4j`)**: exceder `30 req/min` (burst `10`) em `POST /api/v1/monitor/filters/custom` deve retornar HTTP `429` com `Retry-After` e `ProblemDetail` (`code: RATE_LIMIT_EXCEEDED`).

### 3.3 Frontend — Tipagem Estrita, Testes Unitários/UI e Auditoria de Dependências

```powershell
cd frontend

# 1. Verificação estrita TypeScript 7 (zero erros, strict: true, zero any)
npx tsc --noEmit

# 2. Testes unitários e de componentes Vitest + Testing Library (feeds, destaque discreto, som off por padrão, erro isolado + retry, construtor dinâmico, zero dangerouslySetInnerHTML)
npm run test -- src/features/monitor

# 3. Verificação de vulnerabilidades nas dependências npm
npm audit --audit-level=high
```
