# Guia Rápido de Validação (Quickstart): Social, Notícias, Deep Chart e Shell da Plataforma (`007`) + Fundação `shared`

**Feature**: `007-social-noticias-plataforma`  
**Contratos de Referência**: [openapi.yaml](contracts/openapi.yaml) | [modulith-api.md](contracts/modulith-api.md) | [data-model.md](data-model.md) | [research.md](research.md)

Este guia reúne os cenários executáveis ponta a ponta para provar a conformidade funcional (`US1`–`US4`, `FR-001`–`FR-019`, `SC-001`–`SC-007`) e os controles de cibersegurança e engenharia (`G1`–`G8`) após a implementação.

---

## 1. Pré-requisitos e Inicialização do Ambiente

- **Java 25 LTS** (Eclipse Temurin `25.x`), **Node.js 22+ / npm**, **Docker** (com Compose v2 para PostgreSQL 18 + TimescaleDB `2.31.2` e perfil opcional `local-ai` Ollama).
- Arquivo `infra/.env` criado a partir de `infra/.env.example` (nunca versionar chaves no Git):
  - `APP_AI_PROVIDER=gemini` + `GEMINI_API_KEY=<chave_gratuita>` **OU** `APP_AI_PROVIDER=ollama` (com perfil Docker `--profile local-ai` executando `qwen2.5vl:7b`).
  - `FINNHUB_API_KEY=<chave_gratuita>` (opcional; RSS diretos operam sem chave).
  - `APP_CORS_ALLOWED_ORIGINS=http://localhost:5173`
  - `APP_DEEP_CHART_STORAGE_DIR=./data/deep-chart-sanitized` (diretório isolado fora do webroot).

```powershell
# 1. Subir PostgreSQL 18 + TimescaleDB (e opcionalmente Ollama local com --profile local-ai)
docker compose -f infra/docker-compose.yml up -d timescaledb

# 2. Executar backend (Flyway V001..V009 — incluindo V004__shared_rls_helpers_and_reference_seed.sql, V005 e V006 intactas, sem duplicar OHLCV/quotes de 002/004/005 — + V070..V079 rodam automaticamente sob migrator; runtime usa app_user)
cd backend
.\mvnw.cmd spring-boot:run

# 3. Em outro terminal, subir frontend React 19 + Vite 8 + Tailwind 4
cd frontend
npm ci
npm run dev
```

---

## 2. Cenários de Validação Funcional (`US1`–`US4`)

### Cenário 1 (`US1` — Navegação Unificada, Acesso Aberto, Responsividade e Persistência de Moeda)
1. Abrir `http://localhost:5173/` em navegador desktop (`1440×900`) e em viewport mobile (`390×844` retrato e `844×390` paisagem).
2. **Resultado esperado**:
   - Abertura imediata no módulo **Portfólio** (`/portfolio`) sem tela de login, cadastro ou limite de ativos (`SC-001`).
   - Barra superior unificada exibe **Portfólio**, **Radar**, **Stocks**, **Bubble**, **Análise Técnica**, **Social**, **Deep Chart** e dropdown **Monitor** (`Alertas`, `Notícias`, `Money Flow`, `Topo Hunter`); no mobile, converte-se em drawer responsivo sem rolagem horizontal (`SC-002`).
   - Clicar em `Monitor → Money Flow` e `Monitor → Topo Hunter` exibe banner informativo claro de disponibilidade futura sem erro 404 ou quebra de navegação (`FR-001`).
3. Validar persistência de preferências na base da instância (`pl_global_preference` com `owner_id` + RLS):
   ```powershell
   # Estado limpo inicial -> DEVE retornar preferredCurrency = "USD"
   curl.exe -s http://localhost:8080/api/v1/platform/preferences

   # Alterar para EUR e recarregar
   curl.exe -s -X PUT http://localhost:8080/api/v1/platform/preferences `
     -H "Content-Type: application/json" `
     -d '{"preferredCurrency":"EUR","lastActiveModule":"SOCIAL","displayTimezone":"America/Sao_Paulo"}'

   # Confirmar restauração após reload (e depois voltar para USD para os cenários seguintes)
   curl.exe -s http://localhost:8080/api/v1/platform/preferences
   curl.exe -s -X PUT http://localhost:8080/api/v1/platform/preferences `
     -H "Content-Type: application/json" `
     -d '{"preferredCurrency":"USD","lastActiveModule":"PORTFOLIO"}'
   ```

### Cenário 2 (`US2` — Inteligência Social, Consistência `USD` vs `BRL` e Simulação de Queda do X/Twitter)
1. Consultar o ranking social e buscar um ativo com potencial par local em `BRL` (ex.: `POPCAT` ou `DOGE`):
   ```powershell
   curl.exe -s "http://localhost:8080/api/v1/social/ranking?q=POPCAT&sort=engagementScore,desc"
   curl.exe -s "http://localhost:8080/api/v1/social/assets/POPCAT"
   curl.exe -s "http://localhost:8080/api/v1/social/sources/status"
   ```
2. **Resultado esperado**:
   - Ranking e detalhe exibem menções, interações, variação percentual em decimal exato (`DecimalString`), lista de influenciadores públicos (Bluesky) e aviso explícito não-consultivo (`FR-006`, `FR-007`, `FR-010`).
   - **Teste de consistência `USD` vs `BRL` (`SC-003`)**: com `preferredCurrency=USD`, `quoteNavigation.resolvedCurrency` é `USD` e `targetRoute` contém `?quote=USD` (0% de redirecionamento para `BRL`). Alterar temporariamente `preferredCurrency` para `BRL` e consultar um ativo sem par líquido em `BRL` (`POPCAT`): confirmar `resolvedCurrency: "USD"`, `fallbackToUsdApplied: true` e `pairNoticePtBr` explícito informando o par exibido (`FR-008`).
   - **Simulação de bloqueio regional / indisponibilidade do X/Twitter (`FR-009`, `SC-004`)**: em `GET /api/v1/social/sources/status` (e ao ativar o perfil/toggle de teste de indisponibilidade regional), `X_TWITTER` reporta `UNAVAILABLE_REGIONAL` ou `UNAVAILABLE_PAID_ONLY` com `degraded: true` e `userNoticePtBr` claro; na UI, apenas o bloco da fonte afetada exibe o aviso parcial + botão **"Tentar novamente"** (`POST /api/v1/social/sources/refresh`) em `< 3s`, mantendo o ranking das fontes abertas (`BLUESKY_PUBLIC` a cada 30 min e `COINGECKO_TRENDING` em cache de `60 min`, preservando o ciclo consolidado de 30 min) e todos os demais módulos 100% funcionais.

### Cenário 3 (`US3` — Central Curada de Notícias `Monitor → Notícias`)
1. Acessar `Monitor → Notícias` e testar filtros combinados, limpeza e estado vazio:
   ```powershell
   # Feed geral ordenado por recência
   curl.exe -s "http://localhost:8080/api/v1/news?page=0&size=20"

   # Filtro combinado por ativo e categoria
   curl.exe -s "http://localhost:8080/api/v1/news?q=Nvidia&category=STOCKS"

   # Filtro sem correspondência -> lista vazia limpa (HTTP 200), UI exibe estado vazio + botão "Limpar filtros"
   curl.exe -s "http://localhost:8080/api/v1/news?q=ZZZATIVO_INEXISTENTE"
   ```
2. **Resultado esperado**:
   - Retorno em `< 2s` (`SC-005`), títulos/resumos sanitizados (zero HTML executável), marcações clicáveis de ativos citados respeitando estritamente a moeda configurada (`USD` padrão, `FR-013`) e aviso visual explícito de direcionamento externo (`externalSource: true`, `rel="noopener noreferrer"`).
   - Em simulação de timeout/queda dos provedores de notícias do feed unificado macro & cripto (`pl_news_item`: Finnhub `/news?category=general,crypto` e RSS/Atom direto cripto/macro anti-XXE — distinto de `st_stock_news` de `004`), `GET /api/v1/news` mantém visíveis as últimas notícias persistidas com `stale: true`, `asOf` visível e ação manual `POST /api/v1/news/refresh` (`FR-014`).

### Cenário 4 (`US4` — Deep Chart: Leitura Completa, Sem Escala, Segurança de Upload e Limite de Cota IA)
1. **Upload válido com eixo de preços** (captura PNG/JPEG/WebP `<= 10 MB` de gráfico cripto e de ação):
   ```powershell
   curl.exe -i -X POST http://localhost:8080/api/v1/deep-chart/analyses `
     -F "file=@fixtures/btc-1d-valid.png" `
     -F "marketHint=CRYPTO"
   ```
   - **Esperado**: HTTP `201 Created` em `<= 15s` (`SC-006`) com `status: "COMPLETED"`, `priceScaleDetected: true`, tendência, padrões, suportes/resistências (decimais exatos), síntese em PT-BR e `nonAdvisoryDisclaimer` obrigatório (`FR-016`, `FR-017`).
   - Baixar a imagem servida em `GET /api/v1/deep-chart/analyses/{id}/image` e verificar cabeçalho `X-Content-Type-Options: nosniff` e **ausência total de metadados EXIF** (ex.: câmera/GPS/comentários do arquivo original removidos pela re-codificação TwelveMonkeys).
2. **Gráfico legível sem eixo numérico de preços** (`fixtures/eth-no-price-axis.png`):
   - **Esperado**: HTTP `201 Created` com `status: "COMPLETED_PARTIAL_NO_SCALE"`, `priceScaleDetected: false`, `supportRegions: []`, `resistanceRegions: []`, tendência/padrões preenchidos e `partialScaleNotice` transparente (`FR-016`).
3. **Bateria de Segurança de Upload (`FR-018` + Gate G4)**:
   - Arquivo `> 10 MB` → **HTTP `413`** RFC 9457 (`code: "PAYLOAD_TOO_LARGE"`).
   - Arquivo `.svg` com `<script>` ou renomeado para `.png` (poliglota / extensão falsificada) → **HTTP `415`** (`code: "UNSUPPORTED_MEDIA_TYPE"`), bloqueado por *magic bytes* + Apache Tika.
   - Imagem `> 16 MP` (*decompression bomb* ex.: `5000×5000` PNG), imagem `< 100×100`, foto comum (não-gráfico) ou captura extremamente borrada → **HTTP `422`** (`code: "INVALID_IMAGE_CONTENT"`) com orientação prática e sem poluir o histórico.
4. **Simulação de Cota Gratuita IA Atingida (`Clarification #3`)**:
   - Com mock/stub de `429` no provedor Gemini (ou Ollama desligado), `POST /api/v1/deep-chart/analyses` retorna **HTTP `503`** RFC 9457 (`code: "AI_QUOTA_EXCEEDED"`, cabeçalho HTTP `Retry-After` e membros de extensão RFC 9457 sob `additionalProperties: true`: `retryable: true`, `analysisId`, `retryAfterSeconds`) preservando a imagem sanitizada na pré-visualização e todo o histórico anterior.
   - Restaurar o provedor e acionar `POST /api/v1/deep-chart/analyses/{analysisId}/retry` → **HTTP `200`** com leitura concluída sem reenviar o arquivo.
5. **Histórico e Exclusão Irrestrita (`FR-019`)**:
   - `GET /api/v1/deep-chart/analyses` lista histórico recente após recarregar a página; `DELETE /api/v1/deep-chart/analyses/{id}` retorna **HTTP `204`** e remove o registro e o arquivo físico do disco (consulta subsequente retorna `404`).

---

## 3. Verificações de Cibersegurança OWASP ASVS (`G3`, `G4`)

```powershell
# 1. Cabeçalhos de Segurança OWASP em qualquer endpoint
curl.exe -s -D - -o NUL http://localhost:8080/api/v1/platform/navigation
# Validar presença obrigatória de:
# - Content-Security-Policy (default-src 'self'; script-src 'self'; object-src 'none'; frame-ancestors 'none')
# - X-Content-Type-Options: nosniff
# - X-Frame-Options: DENY
# - Referrer-Policy: no-referrer
# - Permissions-Policy: geolocation=(), microphone=(), camera=(), payment=(), usb=()

# 2. CORS Allowlist (origem não autorizada NÃO recebe Access-Control-Allow-Origin)
curl.exe -s -D - -o NUL -H "Origin: https://evil.example" http://localhost:8080/api/v1/platform/navigation

# 3. Bloqueio do Actuator (env/beans/heapdump/mappings -> 403 ou 404; /actuator/health -> 200 sem detalhes)
curl.exe -s -o NUL -w "%{http_code}\n" http://localhost:8080/actuator/health
curl.exe -s -o NUL -w "%{http_code}\n" http://localhost:8080/actuator/env

# 4. Rate Limiting Bucket4j no Deep Chart (4ª chamada em < 60s -> HTTP 429 + Retry-After + ProblemDetail)
1..4 | ForEach-Object {
  curl.exe -s -o NUL -w "Req $_ -> HTTP %{http_code}\n" -X POST http://localhost:8080/api/v1/deep-chart/analyses -F "file=@fixtures/btc-1d-valid.png"
}
```

---

## 4. Pirâmide de Testes Automatizados e Supply Chain (`G1`, `G7`)

```powershell
# Backend: Unitários (BigDecimal/Domínio), Integração Real (Testcontainers PG18 + TimescaleDB + Flyway + RLS),
# Segurança/Contrato (MockMvc Headers/CORS/Upload/429/RFC9457) e Arquitetura (Spring Modulith verify() + ArchUnit)
cd backend
.\mvnw.cmd verify

# Verificação de CVEs (OWASP Dependency-Check >= CVSS 7.0 falha o build) e geração de SBOM CycloneDX
.\mvnw.cmd org.owasp:dependency-check-maven:13.0.0:check org.cyclonedx:cyclonedx-maven-plugin:makeAggregateBom

# Frontend: Tipagem estrita TypeScript 7 (zero any), testes Vitest + Testing Library e auditoria npm
cd ..\frontend
npx tsc --noEmit
npm run test
npm audit --audit-level=high
```

**Critério de Aceite da Validação**: 100% dos testes backend/frontend aprovados (incluindo `ApplicationModules.verify()`, regras hexagonais `ArchUnit`, verificação real de `FORCE ROW LEVEL SECURITY` com helper `sh_current_owner_id()` da `V004__shared_rls_helpers_and_reference_seed.sql` sob papel `app_user` no Testcontainers PostgreSQL 18, preservação de `V005`/`V006` e zero tabelas duplicadas de cotações/OHLCV em `shared` — mantendo `002`/`004`/`005` como Fontes Únicas da Verdade via `CryptoMarketDataPort` e `UsStocksMarketDataPort`), zero CVEs críticos/altos sem mitigação e SBOM `target/bom.json` gerado.
