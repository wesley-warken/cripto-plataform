# Guia Rápido de Validação (Quickstart): Análise Técnica Diária Automatizada (`006-analise-tecnica-auto`)

**Feature**: `006-analise-tecnica-auto`  
**Contratos de Referência**: [openapi.yaml](./contracts/openapi.yaml) | [modulith-api.md](./contracts/modulith-api.md) | [data-model.md](./data-model.md)  
**Objetivo**: Validar ponta a ponta as User Stories `US1`–`US3`, todos os Edge Cases, a publicação atômica das 07:00 BRT, o fallback determinístico de IA e todos os portões constitucionais `G1`–`G8`.

---

## 1. Pré-Requisitos e Subida do Ambiente Local

- **JDK**: Java 25 LTS (Temurin `25.x`)
- **Container Engine**: Docker / Docker Desktop (necessário para PostgreSQL 18 + TimescaleDB `2.31.2` e Testcontainers)
- **Node.js**: Node `22 LTS`+ (para Vite `8.4.0` + TypeScript `7.0.2` + Vitest `5.1.2`)
- **Variáveis de ambiente (`infra/.env`)**:
  - `APP_AI_PROVIDER=deterministic` (ou `gemini` com `GEMINI_API_KEY` gratuita, ou `ollama` com perfil `local-ai` rodando `gemma3:12b`/`gemma3:4b`)
  - `APP_CORS_ALLOWED_ORIGINS=http://localhost:5173`

### 1.1 Subir infraestrutura, backend e frontend

```powershell
# 1. Subir PostgreSQL 18 + TimescaleDB 2.31.2 (perfil opcional: --profile local-ai para Ollama)
docker compose -f infra/docker-compose.yml up -d timescaledb

# 2. Iniciar o Monólito Modular Spring Boot 4.1.3 (executa Flyway V001..V079 incluindo V060..V063)
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"

# 3. Em outro terminal, iniciar o Frontend React 19.3.1 + Vite 8.4.0
cd frontend
npm ci
npm run dev
```

- **Backend**: `http://localhost:8080/api/v1/technical-analysis/batches/latest`
- **Frontend**: `http://localhost:5173/technical-analysis`

---

## 2. Cenários de Validação Funcional (Ponta a Ponta)

### Cenário A — US1: Abas Isoladas, 6 Colunas, Tooltips e `Padrão Gráfico = Nenhum` (`FR-001`–`FR-007`)

1. Consultar os metadados do lote ativo para ambos os mercados:
   ```powershell
   curl.exe -i "http://localhost:8080/api/v1/technical-analysis/batches/latest"
   ```
   - **Esperado**: HTTP `200 OK`, cabeçalhos OWASP presentes (`Content-Security-Policy`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`), 1 lote `PUBLISHED` para `CRYPTO` (até 250 ativos) e 1 lote `PUBLISHED` para `US_STOCKS` (até 200 ativos), `currency: "USD"`, `nonAdvisoryDisclaimer` preenchido e `availablePatterns` listado.
2. Abrir `http://localhost:5173/technical-analysis` e alternar entre **Cripto** e **Ações Americanas (Stocks)**:
   - **Esperado**:
     - Exatamente 6 colunas visíveis em ambas as abas: `Ativo/Ticker`, `Sentimento`, `Padrão Gráfico`, `Estágio do Padrão`, `Data da Análise` e `Ver análise`.
     - Zero mistura de ativos (nenhum ticker de ação EUA na aba Cripto e vice-versa).
     - Passar o mouse, focar via teclado (`Tab`) e tocar (viewport mobile) em **Sentimento** exibe tooltip explicativo ancorado nas médias móveis (ex.: `SMA 20` vs `SMA 50` em `Neutro`).
     - Passar o mouse / focar em **Estágio do Padrão** de um ativo com padrão detectado exibe probabilidade na coluna `Padrão Gráfico` e tooltip contextual do estágio (`Emergente`, `Rompimento`, `Reteste` ou `Histórico`).
     - Ativos sem padrão mostram `Nenhum` sem probabilidade artificial e `—` na coluna `Estágio do Padrão` sem quebrar tooltip, mantendo `Ver análise` habilitado.

### Cenário B — Publicação Atômica Pré-07:00 BRT e Preservação de Fim de Semana / Feriado EUA (`FR-002`, `FR-003`, `SC-002`)

1. **Validação pré-07:00 e durante `PROCESSING`**:
   - Via suíte de integração (`DailyBatchAtomicityIntegrationTest`), avançar `Clock` injetável para `06:59:59 BRT` e durante a fase `PROCESSING` de um novo lote:
   - Consultar `GET /api/v1/technical-analysis/analyses?market=CRYPTO`.
   - **Esperado**: 100% dos registros retornados pertencem ao lote `PUBLISHED` do dia anterior (mesmo `batchId` e mesma `analysisDate`), zero lista vazia e zero mistura de datas; após a promoção atômica (`PROCESSING → PUBLISHED`), 100% das consultas retornam imediatamente o novo lote (cache `ta-latest-batch` invalidado em `afterCommit`).
2. **Validação de fim de semana / feriado oficial nos EUA**:
   - Fixar `Clock` em um sábado ou feriado oficial NYSE/Nasdaq (ex.: *Thanksgiving* às `07:00 BRT`) e acionar o scheduler diário:
   - **Esperado**: `CRYPTO` publica novo lote com a data do dia; `US_STOCKS` pula a geração preservando integralmente o último lote `PUBLISHED` de dia útil com sua `analysisDate` original e `dataStatus: "NON_TRADING_DAY_PRESERVED"`.

### Cenário C — US2: Filtros Multicoluna AND + Multi-Estágio OR + Busca + Estado Vazio + Isolamento por Aba (`FR-008`–`FR-012`, `SC-003`)

1. Consultar combinação de 3 colunas + busca diretamente na API:
   ```powershell
   curl.exe -s "http://localhost:8080/api/v1/technical-analysis/analyses?market=US_STOCKS&sentiment=BULLISH&pattern=CANAL_DE_ALTA&stages=EMERGENTE&stages=ROMPIMENTO&stages=RETESTE&query=nv"
   ```
   - **Esperado**: HTTP `200 OK` em `< 250 ms` (`SC-003 <= 2s`); cada item retornado satisfaz simultaneamente `market=US_STOCKS` **E** `sentiment=BULLISH` **E** `patternCode=CANAL_DE_ALTA` **E** `patternStage IN (EMERGENTE, ROMPIMENTO, RETESTE)` **E** correspondência parcial case-insensitive para `"nv"`.
2. Na interface web:
   - Aplicar `Sentimento = Bullish` + `Padrão Gráfico = Canal de Alta` + `Estágio = Emergente | Rompimento | Reteste` na aba `Ações Americanas (Stocks)`.
   - Alternar para `Cripto` e retornar para `Ações Americanas (Stocks)` → **Esperado**: filtros da aba EUA preservados integralmente e não aplicados na aba Cripto.
   - Forçar combinação sem correspondência (ex.: `pattern=NENHUM` + `stages=ROMPIMENTO` ou busca inexistente `"ZZZZZZ"`) → **Esperado**: estado vazio informativo exibido com botão **`Limpar filtros`**; 1 clique restaura a listagem completa da aba ativa.

### Cenário D — US3: `Ver análise`, Gráfico Anotado, Tela Cheia 1-Clique + `ESC` em Camadas e Falha Isolada do Gráfico (`FR-013`–`FR-017`, `SC-006`–`SC-008`)

1. Com filtros ativos na tabela (ex.: `Sentimento = Bullish`), clicar em **`Ver análise`** em um ativo com padrão detectado e depois repetir em um ativo com `Padrão Gráfico = Nenhum`:
   - **Esperado**:
     - Layout em 2 painéis (Desktop lado a lado; Mobile empilhado sem rolagem horizontal).
     - Painel esquerdo renderiza gráfico TradingView Lightweight Charts 5.3 com candles diários, linhas horizontais de Suporte/Resistência e — apenas quando há padrão — geometria do padrão e marcadores de rompimento/reteste (sem geometria artificial em `Nenhum`).
     - Painel direito exibe comentário técnico em PT-BR, painel **`Regiões Importantes`** com níveis exatos em `USD` (com cor + rótulo `Suporte`/`Resistência`) e o **aviso permanente de postura não-consultiva**.
2. Clicar em **Expandir tela cheia** no painel esquerdo → pressionar **`ESC`**:
   - **Esperado**: apenas a tela cheia fecha, retornando ao `Ver análise` com todas as anotações preservadas; clicar em fechar `Ver análise` retorna à tabela com **todos os filtros multicoluna e busca integralmente preservados**.
3. **Resiliência a falha pontual do gráfico (`FR-016`)**:
   - Simular erro HTTP `503` em `GET /api/v1/technical-analysis/analyses/{analysisId}/chart` (via interceptação DevTools ou teste Vitest/MSW):
   - **Esperado**: painel esquerdo exibe mensagem amigável + botão **`Tentar novamente`**; painel direito permanece 100% íntegro com comentário técnico, `Regiões Importantes`, metadados e aviso não-consultivo.

### Cenário E — Comentário Sob Demanda com Cache Diário, Fallback Determinístico, Guardrail Não-Consultivo e Bucket4j (`FR-013`, `FR-017`, `G4`, `G5`, `G8`)

1. Primeira chamada em cache-miss:
   ```powershell
   curl.exe -i -X POST "http://localhost:8080/api/v1/technical-analysis/analyses/{analysisId}/commentary"
   ```
   - **Esperado**: `200 OK` com `cacheHit: false`, `source: "AI_GEMINI" | "AI_OLLAMA" | "DETERMINISTIC_FALLBACK"`, texto PT-BR livre de recomendações imperativas de compra/venda e com `nonAdvisoryDisclaimer`.
2. Segunda chamada para o mesmo `analysisId` no mesmo lote:
   - **Esperado**: `200 OK` em `< 50 ms` com `cacheHit: true` e **zero** nova chamada ao provedor de IA.
3. Simular indisponibilidade/cota esgotada da IA (`APP_AI_PROVIDER=gemini` com endpoint indisponível ou mock 429):
   - **Esperado**: degradação transparente retornando `200 OK` com `source: "DETERMINISTIC_FALLBACK"` e comentário estruturado ancorado exclusivamente nos números reais do ativo (`SMA 20/50`, padrão/estágio e `Regiões Importantes`).
4. Disparar 4 requisições consecutivas de cache-miss em `< 1 min` para diferentes `analysisId`:
   - **Esperado**: a 4ª requisição retorna HTTP `429 Too Many Requests`, cabeçalho `Retry-After` e corpo `application/problem+json` (`code: "RATE_LIMIT_EXCEEDED"`).

---

## 3. Comandos de Verificação Automatizada (Pirâmide Completa — Gate `G7`)

### 3.1 Backend (Unitários `BigDecimal`, Testcontainers PG18/Flyway, Segurança MockMvc, Spring Modulith & ArchUnit)

```powershell
cd backend

# 1. Testes unitários puros de domínio (SMA, padrões geométricos, estágios, S/R, Nenhum, fallback e guardrail)
.\mvnw.cmd test "-Dtest=com.cryptostocks.technicalanalysis.domain.**.*Test"

# 2. Testes de integração reais com Testcontainers (PostgreSQL 18 + Flyway V060..V063 + atomic swap + filtros AND/OR)
.\mvnw.cmd test "-Dtest=com.cryptostocks.technicalanalysis.**.*IntegrationTest"

# 3. Testes de contrato REST e segurança (headers OWASP, @Valid, RFC 9457, SQLi/XSS query guard, Bucket4j 429)
.\mvnw.cmd test "-Dtest=com.cryptostocks.technicalanalysis.adapter.in.web.*Test"

# 4. Verificação arquitetural Spring Modulith (ApplicationModules.verify) + ArchUnit (pureza domain, zero double/float)
.\mvnw.cmd test "-Dtest=TechnicalAnalysisArchitectureTest"

# 5. Verificação de Supply Chain (OWASP Dependency-Check CVEs + SBOM CycloneDX)
.\mvnw.cmd verify -Powasp-check cyclonedx:makeAggregateBom
```

### 3.2 Frontend (TypeScript `strict`, Vitest, Testing Library e Auditoria de Dependências)

```powershell
cd frontend

# 1. Checagem estrita de tipos TypeScript 7.0.2 (zero any)
npx tsc --noEmit

# 2. Testes de componentes, filtros AND/OR, isolamento por aba, ESC em camadas e fallback do gráfico
npx vitest run src/features/technical-analysis

# 3. Verificação de build de produção Vite 8.4.0 + auditoria de CVEs
npm run build
npm audit --audit-level=high
```

---

## 4. Critérios Objetivos de Aprovação

- Todos os testes unitários de domínio passam com 0 usos de `double`/`float` (`ArchUnit` verde).
- `ApplicationModules.verify()` passa sem ciclos nem acesso interno a `radar`/`stocks`.
- Migrações `V060`–`V063` aplicam de forma limpa em PostgreSQL 18 real via Testcontainers com `hibernate.ddl-auto=validate`.
- Todos os endpoints seguem estritamente [openapi.yaml](./contracts/openapi.yaml), retornam cabeçalhos OWASP ASVS L2 e formatam erros em RFC 9457 (`application/problem+json`) sem stack traces.
- `tsc --noEmit`, `vitest run` e `npm run build` concluem com exit code `0`, sem `dangerouslySetInnerHTML` e preservando o aviso não-consultivo em 100% das visualizações (`SC-007`).
