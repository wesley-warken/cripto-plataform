# Pesquisa Técnica e Decisões Arquiteturais (Fase 0): Social, Notícias, Deep Chart e Shell da Plataforma (`007`) + Núcleo Transversal (`shared`)

**Feature**: `007-social-noticias-plataforma`  
**Módulos Cobertos**: `com.cryptostocks.platform` (Shell Global, Social, Notícias, Deep Chart) e núcleo fundacional `com.cryptostocks.shared`  
**Data**: 2026-11-26  
**Referências Normativas**: `.specify/memory/constitution.md` (v1.0.0, Princípios I–VI e Gates G1–G8) e `specs/007-social-noticias-plataforma/spec.md` (incluindo as 3 Clarifications da Sessão 2026-11-26)

---

## Sumário das Decisões (Todas as Incógnitas Resolvidas)

Todas as incógnitas arquiteturais da Fase 0 para a fundação da plataforma (`shared`) e para o módulo `platform` (`007`) foram resolvidas abaixo com versões 2026 GA fixadas, fontes 100% gratuitas/locais auditadas e controles de cibersegurança OWASP ASVS Nível 2 desde o primeiro commit.

---

## 1. Runtime Java, Tríade Spring 2026 e Alinhamento com a Constituição

- **Decision**: Adotar **Java 25 LTS** (Eclipse Temurin `25.x`, Virtual Threads habilitados via `spring.threads.virtual.enabled=true`, Generational ZGC e `ScopedValue`) combinado com a tríade 100% GA harmonizada **Spring Boot `4.1.3`** (Spring Framework `7.0.x`, Spring Security `7.0.x`, Jakarta EE 11, Jackson 3 `tools.jackson.*`) + **Spring Modulith `2.1.2`** + **Spring AI `2.0.2`**, com **Flyway `13.13.0`** (`spring-boot-starter-flyway` obrigatório no Boot 4), **PostgreSQL 18 + TimescaleDB `2.31.2`** (`timescale/timescaledb:2.31.2-pg18`), **Caffeine `3.3.1`** atrás de Spring Cache (pronto para L2 Redis via perfil `redis`), **Resilience4j `2.4.0`**, **Bucket4j `8.22.0`**, **Testcontainers `2.0.5`** e **ArchUnit `1.5.1`**. No frontend: **React `19.3.1`** + **TypeScript `7.0.2`** (`strict: true`) + **Vite `8.4.0`** + **Tailwind CSS `4.3.5`** + **React Router `8.5.3`** + **TanStack Query `5.108.4`** + **TanStack Table `8.21.3`** + **TradingView Lightweight Charts `5.3.0`** + **Vitest `5.1.2`**.
- **Rationale**:
  - Atende integralmente ao Princípio I da Constituição (`Java LTS 21+`, Spring Boot e Spring Modulith). A stack travada da plataforma — **Java 25 LTS**, **Spring Boot `4.1.3`**, **Spring Modulith `2.1.2`**, **Spring AI `2.0.2`**, **PostgreSQL 18 + TimescaleDB `2.31.2`**, **React `19.3.1`**, **TypeScript `7.0.2`**, **Vite `8.4.0`**, **Tailwind CSS `4.3.5`**, **ArchUnit `1.5.1`** e **Testcontainers `2.0.5`** — é 100% composta por releases GA em suporte OSS ativo, eliminando dívida de EOL/CVEs (Gate G7) sem qualquer dependência milestone ou RC.
  - Java 25 LTS finaliza JEP 491 (*unpinning* de *virtual threads* em blocos `synchronized`) e `ScopedValue`, permitindo propagação determinística e sem vazamentos de `OwnerId` entre threads virtuais (substituindo `ThreadLocal` frágil).
  - Jackson 3 (`tools.jackson.databind.json.JsonMapper`) com `StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN` garante serialização exata de decimais sem notação científica em todos os 7 módulos (Gate G2).
  - Spring `RestClient` substitui `RestTemplate` (descontinuado), padronizando clientes HTTP seguros em toda a plataforma.
- **Alternatives Considered**:
  - *Linhas legadas de gerações anteriores do Spring Boot em fim de ciclo OSS*: Rejeitadas por gerarem risco imediato de CVEs sem correção no OWASP Dependency-Check.
  - *Linhas futuras em pré-lançamento / Release Candidate*: Rejeitadas para manter 100% da BOM em releases GA estáveis; permanecem elegíveis apenas após disponibilidade GA harmonizada.
  - *Java 21 LTS*: Alternativa viável, porém com janela de suporte mais curta (2028 vs 2030/2031) e sem finalização plena de `ScopedValue` e JEP 491.

---

## 2. Hardening Spring Security 7 sem Login na Fase 1 + Prontidão para Fase 2 (JWT/OAuth2 + PostgreSQL RLS com `ScopedValue`)

- **Decision**:
  1. **Spring Security 7 sempre ativo (sem desabilitar o filtro)**: `SecurityFilterChain` 100% *stateless* (`SessionCreationPolicy.STATELESS`), `httpBasic` e `formLogin` desabilitados, `csrf` desabilitado para API REST JSON *stateless* protegida por CORS restritivo na Fase 1 (com transição prevista para Bearer JWT ou cookie+CSRF na Fase 2), `authorizeHttpRequests` com política *default-deny* (`permitAll()` apenas em `/api/v1/**` e `/actuator/health{,/liveness,/readiness}`; `anyRequest().denyAll()`).
  2. **Cabeçalhos OWASP ASVS Nível 2 em 100% das respostas HTTP** (conforme Princípio III / Gate G4):
     - `Content-Security-Policy`: `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self'; connect-src 'self'; frame-ancestors 'none'; object-src 'none'; base-uri 'self'; form-action 'self'` (sem `unsafe-inline` nem `unsafe-eval` em `script-src`).
     - `X-Content-Type-Options: nosniff`
     - `X-Frame-Options: DENY`
     - `Referrer-Policy: no-referrer` *(adotado estritamente conforme Princípio III da Constituição, evitando vazar caminhos internos ou tickers ao clicar em notícias/links externos)*.
     - `Permissions-Policy: geolocation=(), microphone=(), camera=(), payment=(), usb=()`
     - `Strict-Transport-Security: max-age=31536000; includeSubDomains` (ativo via HTTPS com `server.forward-headers-strategy=framework`).
  3. **CORS por *allowlist* estrita**: `APP_CORS_ALLOWED_ORIGINS` (padrão dev `http://localhost:5173`, **nunca `*`**), métodos `GET, POST, PUT, PATCH, DELETE, OPTIONS`, `allowedHeaders`: `Content-Type, Accept, X-Request-Id, Idempotency-Key, Authorization`, `exposedHeaders`: `Retry-After, X-Request-Id`, `allowCredentials=false`, `maxAge=3600`.
  4. **Spring Boot Actuator bloqueado**: exposição pública restrita exclusivamente a `health` (`show-details=never`, `show-components=never`); `info` e métricas opcionais restritos à interface local `127.0.0.1:8081`; endpoints sensíveis (`env`, `heapdump`, `beans`, `mappings`, `shutdown`) explicitamente desabilitados.
  5. **Fronteira de Titularidade (`OwnerContextPort`) + PostgreSQL RLS pronto para Fase 2**:
     - Na Fase 1, `OwnerContextFilter` vincula em Java 25 `ScopedValue<OwnerId>` o UUID determinístico da instância (`00000000-0000-0000-0000-000000000001`, configurável via `APP_DEFAULT_OWNER_ID`).
     - `RlsJpaTransactionManager` executa `SELECT set_config('app.current_owner_id', ?, true)` no início de toda transação JDBC (`is_local = true`, descartado automaticamente no `COMMIT`/`ROLLBACK` — 100% seguro com pool HikariCP), apoiado pela função auxiliar SQL `sh_current_owner_id()` criada na migração **`V004__shared_rls_helpers_and_reference_seed.sql`** (junto ao seed de referência compartilhado em `sh_assets`/`sh_fx_rates`). O núcleo `shared` **não** cria tabelas duplicadas de cotações spot nem de candles OHLCV: `002 radar` (`rd_ohlcv_candle` via `CryptoMarketDataPort`), `004 stocks` (`st_stock_quote_snapshot`/`st_stock_ohlcv_daily` via `UsStocksMarketDataPort`) e `005 bubble` (`bb_b3_quote_snapshot`) são as únicas Fontes da Verdade de mercado, mantendo `V005__shared_data_source_status.sql` e `V006__shared_user_favorites.sql` intactas.
     - O runtime conecta no PostgreSQL usando o papel não-superusuário `app_user` (`NOBYPASSRLS`), enquanto migrações Flyway rodam sob o papel `migrator`. Todas as tabelas pertencentes ao usuário (`pl_global_preference`, `pl_deep_chart_analysis`, `sh_user_favorites` e todas as tabelas pessoais dos módulos `001`–`003`) ativam `ENABLE ROW LEVEL SECURITY` e `FORCE ROW LEVEL SECURITY` com política `AS RESTRICTIVE`.
     - `spring.jpa.open-in-view=false` e `spring.jpa.hibernate.ddl-auto=validate` impedem consultas fora de fronteira transacional e proíbem mutação implícita de schema.
     - Na Fase 2 (introdução de login OAuth2/OIDC/JWT), basta substituir o adaptador de `OwnerContextFilter` para ler `jwt.getSubject()` sem alterar uma única linha do domínio, dos casos de uso ou do esquema SQL.
- **Rationale**: Atende simultaneamente ao acesso aberto imediato sem cadastro da Fase 1 (`FR-002`, `FR-004`) e ao requisito NON-NEGOTIABLE de Cybersecurity by Design e prontidão multiusuário sem migração destrutiva (Princípio III, Gates G3 e G4).
- **Alternatives Considered**:
  - *Desabilitar Spring Security na Fase 1*: Rejeitado — viola Princípio III e deixa a aplicação sem headers de segurança, CORS validado e default-deny.
  - *Armazenar preferências e histórico do Deep Chart apenas em `localStorage` do navegador*: Rejeitado pela Clarification #1 de `007` — dados devem residir na base única da instância com `owner_id` e validação de servidor.
  - *`ThreadLocal` + `SET app.current_owner_id` em nível de sessão PostgreSQL*: Rejeitado — risco severo de vazamento de contexto entre requisições em pool HikariCP e virtual threads.

---

## 3. Rate Limiting (Bucket4j), Proteção Anti-SSRF, Sanitização Anti-XSS/Log Injection e Erros RFC 9457

- **Decision**:
  - **Bucket4j `8.22.0`** (`bucket4j_jdk17-core`) em `OncePerRequestFilter` de alta precedência apoiado por Caffeine (pronto para troca por `LettuceBasedProxyManager` sob perfil `redis`), com três faixas por cliente:
    - **Leitura (`GET /api/v1/**`)**: `120 req/min` (rajada `40`).
    - **Escrita (`POST|PUT|PATCH|DELETE /api/v1/**` exceto consultas `/query` e IA)**: `30 req/min` (rajada `10`).
    - **IA / Pesado (`POST /api/v1/deep-chart/analyses`, `POST /api/v1/deep-chart/analyses/{id}/retry`, atualizações manuais forçadas `/refresh` e comentários de IA em `004`/`006`)**: **`3 req/min` E `15 req/hora`**.
    - Excesso retorna HTTP `429 Too Many Requests` em formato RFC 9457 (`code: "RATE_LIMIT_EXCEEDED"`) + cabeçalho `Retry-After`.
  - **Proteção Anti-SSRF (`SafeHttpClientPort` / `OutboundUrlValidator`)**:
    - Protocolo exclusivamente `https://` (única exceção controlada: `http://localhost:11434` ou `http://ollama:11434` somente para `OllamaAiAdapter` quando `app.ai.provider=ollama`).
    - *Allowlist* fechada de hosts públicos gratuitos aprovados (Binance, CoinGecko, Alternative.me, AwesomeAPI, Frankfurter, SEC EDGAR, Finnhub, Yahoo Finance, FRED, Nasdaq, brapi.dev, B3, Bluesky `public.api.bsky.app`, Google Gemini `generativelanguage.googleapis.com` e lista explícita de domínios RSS curados).
    - Resolução DNS prévia à conexão bloqueando faixas privadas/internas: loopback (`127.0.0.0/8`, `::1`), RFC1918 (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`), link-local/metadata cloud (`169.254.0.0/16`, `fe80::/10`) e ULA (`fc00::/7`) — mitigando *DNS rebinding*.
    - Redirecionamentos automáticos desabilitados (`HttpClient.Redirect.NEVER`), timeouts rígidos (`5s` conexão, `10s` leitura; `30s` para inferência de IA), limite máximo de corpo de resposta (ex.: `2 MB` para RSS/JSON) e **Resilience4j `2.4.0`** (`CircuitBreaker`, `TimeLimiter`, `Retry` com *exponential backoff + jitter* apenas para falhas transitórias idempotentes e `RateLimiter`).
  - **Sanitização (`TextSanitizerPort`)**:
    - **OWASP Java HTML Sanitizer `20261110.1`** com `PolicyFactory` vazia (`new HtmlPolicyBuilder().toFactory()`) removendo 100% de tags HTML/scripts em textos livres, títulos e resumos de notícias/perfis sociais.
    - Normalização Unicode NFC, remoção de caracteres de controle ASCII (exceto quebras válidas quando permitido) e sanitização anti-*Log Injection* (remoção de `\r`, `\n` e sequências ANSI em logs estruturados ECS + `SecretRedactingConverter` mascarando tokens/API keys).
    - Validação estrita de URLs externas armazenadas (`https://` obrigatório; bloqueio absoluto de `javascript:`, `data:`, `vbscript:`); renderização no frontend sempre sem `dangerouslySetInnerHTML` e com `rel="noopener noreferrer" target="_blank"`.
  - **Tratamento Centralizado RFC 9457 (`GlobalProblemDetailHandler`)**:
    - `spring.mvc.problemdetails.enabled=true`, `Content-Type: application/problem+json`, esquema canônico `ProblemDetail` com as 9 propriedades padrão (`type`, `title`, `status`, `detail`, `instance`, `code`, `timestamp`, `traceId`, `violations` com `{field, message, rejectedValue}`) e `additionalProperties: true` para membros de extensão RFC 9457 (como `analysisId`, `retryable` e `retryAfterSeconds`, combinados ao cabeçalho HTTP `Retry-After`), códigos padronizados (`VALIDATION_ERROR`, `RESOURCE_NOT_FOUND`, `BUSINESS_RULE_VIOLATION`, `RATE_LIMIT_EXCEEDED`, `PAYLOAD_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE`, `INVALID_IMAGE_CONTENT`, `AI_QUOTA_EXCEEDED`, `UPSTREAM_UNAVAILABLE`), **jamais expondo stack traces, SQL, nomes de classes ou hosts internos**.
- **Rationale**: Cobre integralmente OWASP ASVS V4/V5/V12/V13 e evita abuso de cotas gratuitas de IA e ataques via feeds externos ou entradas do usuário.
- **Alternatives Considered**:
  - *Rate limiting apenas no proxy reverso (Nginx)*: Rejeitado como único controle — em desenvolvimento local e testes `MockMvc` a proteção precisa ser verificável diretamente na aplicação (Gate G7).
  - *Regex artesanal para sanitizar HTML/XSS*: Rejeitado — frágil diante de *mutation XSS* e codificações mistas; OWASP Java HTML Sanitizer é padrão auditado.

---

## 4. Fontes 100% Gratuitas de Social e Notícias (2026) + Degradação Graciosa Regional (X/Twitter)

- **Decision**:
  - **Módulo Social (ciclo consolidado de 30 minutos via scheduler desacoplado)**:
    1. **Bluesky Public AppView API** (`https://public.api.bsky.app/xrpc/app.bsky.feed.searchPosts`): acesso público sem chave de API (~3.000 req/5 min por IP). Coleta escalonada a cada **30 minutos** dos principais termos/tickers cripto (~30–50 consultas por ciclo = `< 1%` da cota), extraindo volume de menções, interações (likes, reposts, replies), variação percentual frente ao snapshot anterior e perfis de autores/influenciadores públicos reais (com handle, alcance/seguidores e engajamento).
    2. **CoinGecko Demo API** (`/api/v3/search/trending`) em **cache de `60 minutos` (`720 req/mês`, `7,2%`)**: cadência reduzida de 30 min para **60 min** para reconciliar com rigor o orçamento mensal compartilhado da plataforma (`10.000 req/mês`), mantendo Bluesky Public AppView e demais feeds públicos sem cota em **30 min** (garantindo que o módulo Social continue atualizando em ciclo consolidado de 30 min conforme `007/spec.md` `FR-006`).
       - **Orçamento Reconciliado CoinGecko Demo API (`10.000 req/mês`)**:
         - `002 radar`: **`7.200 req/mês` (`72,0%`)**
         - `007 platform` (`/api/v3/search/trending` a cada `60 min`): **`720 req/mês` (`7,2%`)**
         - **Total Planejado da Plataforma**: **`7.920 req/mês` (`79,2% < 80%`)**
         - **Margem de Segurança (*Headroom*)**: **`2.080 req/mês` (`20,8%`)**, com **Resilience4j retry cap** (máx. 1 retry apenas em falhas transitórias de transporte/5xx, nunca em HTTP `429`) e **backoff adaptativo** (honrando `Retry-After` e estendendo temporariamente o cache de `60 min` para `120 min` sob pressão de cota) para manter o consumo real estritamente **`< 80%` inclusive com retries**.
    3. **Reddit OAuth2 (Adaptador Opcional Desligado por Padrão)**: como endpoints não autenticados `.json`/`.rss` do Reddit foram bloqueados (`403 Forbidden`) em 2026, o adaptador permanece plugável apenas quando `REDDIT_CLIENT_ID`/`REDDIT_CLIENT_SECRET` são configurados pelo operador (`100 req/min`); ausente, registra estado `DISABLED` sem impactar o módulo.
    4. **X/Twitter — Degradação Parcial Graciosa Explícita**: em 2026 o acesso programático completo ao X/Twitter exige planos pagos e pode sofrer restrições/bloqueios regionais (como o histórico de bloqueios no Brasil). A fonte `X_TWITTER` é modelada explicitamente em `pl_social_source_status` com estado `UNAVAILABLE_PAID_ONLY` ou `UNAVAILABLE_REGIONAL` (e em testes/simulações de queda de qualquer fonte externa, transição automática via `CircuitBreaker` para `DEGRADED`/`UNAVAILABLE_REGIONAL`), exibindo aviso claro e não-intrusivo apenas no bloco da fonte afetada com botão de tentar novamente, preservando 100% do ranking agregado das fontes abertas disponíveis (Bluesky + CoinGecko Trending) e a última leitura válida em cache (*stale-while-revalidate*).
  - **Central de Notícias (`Monitor → Notícias`, `pl_news_item`, cadência de 30 minutos — Fronteira Exclusiva `007` vs `004`)**:
    1. **Finnhub Free Tier** (`/api/v1/news?category=general` e `category=crypto`): `60 req/min` (chave gratuita via `FINNHUB_API_KEY`), alimentando exclusivamente o **feed unificado de notícias Macro e Cripto** (sem chamar `/company-news`).
    2. **Direct Crypto & Macro Publisher RSS/Atom Feeds** (sem chave): CoinDesk, Cointelegraph, Decrypt, CNBC Macro/Markets e InfoMoney Macro/Mercados — consultados educadamente a cada 30 min com `If-None-Match` (ETag) e `If-Modified-Since`.
    3. **Fronteira Explícita de Notícias (`007 platform` vs `004 stocks` — ZERO Coleta Duplicada)**:
       - **`pl_news_item` (`007 platform`)** ingere exclusivamente o **feed unificado macro & cripto** (RSS/Atom direto de publishers cripto/macro com XXE desabilitado + Finnhub `/news?category=general,crypto`).
       - **`st_stock_news` (`004 stocks`)** é a proprietária exclusiva de **notícias corporativas e específicas por ticker de ações dos EUA** via **Finnhub `/company-news`** + **SEC EDGAR 8-K**.
       - Fica garantida **ZERO coleta duplicada** dos mesmos feeds RSS/Atom, de SEC EDGAR 8-K ou de Finnhub `/company-news` entre `004` e `007`.
    4. **Hardening XXE Obrigatório nos Parsers XML/RSS/Atom**: toda fábrica `DocumentBuilderFactory` / `SAXParserFactory` / `XMLInputFactory` configura obrigatoriamente `http://apache.org/xml/features/disallow-doctype-decl=true`, `external-general-entities=false`, `external-parameter-entities=false` e `load-external-dtd=false`, eliminando vetores XXE e *billion laughs*.
    5. **Deduplicação, Extração de Ativos e Preservação em Falha**: normalização de URL canônica + `SHA-256` (`url_hash`) para evitar duplicatas entre Finnhub e RSS; extração determinística de ativos citados cruzada com `AssetDirectoryPort` (`sh_assets`) para gerar *tags* clicáveis tipadas (`CRYPTO`, `US_STOCK`, `B3_STOCK`); em falha temporária dos provedores, serve o último feed persistido com `asOf` explícito, `stale: true` e ação manual de recarregar (`FR-014`).
- **Rationale**: Evita APIs descontinuadas em 2026 (CryptoPanic Free, CryptoCompare Free, Reddit sem OAuth2), cumpre 100% a política de custo zero (Princípio IV / Clarification #2) e resolve de forma estrutural a dor de bloqueios regionais no Brasil (`FR-009`).
- **Alternatives Considered**:
  - *CryptoPanic Free API*: Rejeitado — plano gratuito para desenvolvedores foi descontinuado.
  - *Scraping HTML de X/Twitter ou Nitter*: Rejeitado — viola termos de serviço, quebra constantemente, sofre bloqueios regionais/CAPTCHAs e compromete a previsibilidade operacional.
  - *LunarCrush*: Rejeitado — API requer assinatura paga para rankings sociais e influenciadores.

---

## 5. Pipeline de Segurança de Upload em 4 Estágios para o `Deep Chart` (`<= 10 MB`)

- **Decision**: Implementar um pipeline determinístico de defesa em profundidade de **4 estágios** no servidor (`platform/adapter/out/storage` + `platform/application/service`) antes de qualquer persistência ou envio ao modelo multimodal:
  - **Pré-barreira HTTP/Multipart**: `spring.servlet.multipart.max-file-size=10MB` e `max-request-size=11MB` (rejeição imediata com HTTP `413 Payload Too Large` RFC 9457 antes de carregar em memória). Formatos aceitos exclusivamente: **PNG**, **JPEG** e **WebP** (SVG, HTML, GIF, TIFF, BMP, PDF e executáveis terminantemente bloqueados).
  - **Estágio 1 — Verificação de *Magic Bytes* + Apache Tika `4.2.0`**:
    - Inspeção dos bytes iniciais reais (`89 50 4E 47 0D 0A 1A 0A` para PNG; `FF D8 FF` para JPEG; `RIFF....WEBP` para WebP) **em conjunto** com `Tika.detect(byte[])` (`org.apache.tika:tika-core:4.2.0`).
    - Varredura rápida contra assinaturas proibidas (`<svg`, `<!DOCTYPE`, `<script`, `<html`, `%PDF`) mesmo em arquivos poliglotas. Falha retorna HTTP `415 Unsupported Media Type` (`UNSUPPORTED_MEDIA_TYPE`) ou `422 Unprocessable Content` (`INVALID_IMAGE_CONTENT`) com orientação prática.
  - **Estágio 2 — Guarda Anti-*Decompression Bomb* e Nitidez Mínima (`16 MP`)**:
    - Leitura exclusiva dos cabeçalhos de dimensão via `ImageReader.getWidth(0)` / `getHeight(0)` **antes** de decodificar a matriz de pixels em RAM.
    - Rejeição imediata se `width > 4096 || height > 4096 || (long) width * height > 16_777_216` (16 megapixels — previne OOM via PNG/WebP malicioso) ou se `width < 100 || height < 100` (captura excessivamente pequena/ilegível).
  - **Estágio 3 — Decodificação Completa + Re-codificação Limpa (TwelveMonkeys `3.14.0`)**:
    - Decodificação com JDK `ImageIO` + **TwelveMonkeys ImageIO `3.14.0`** (`imageio-core`, `imageio-jpeg`, `imageio-webp`) para um novo `BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)` (redimensionando proporcionalmente se a maior dimensão exceder `2048px` para eficiência de visão e proteção de memória, seguido de revalidação pós-redimensionamento garantindo `width >= 100 && height >= 100` — rejeitando com HTTP `422` `INVALID_IMAGE_CONTENT` capturas excessivamente panorâmicas que reduzam um dos eixos abaixo de `100px`).
    - Re-codificação limpa em PNG (ou JPEG q=90), **destruindo 100% de metadados EXIF/XMP/IPTC, perfis ICC malformados, chunks de comentário e payloads anexados após EOF** (arquivos poliglotas).
    - Checagem heurística rápida de nitidez/contraste básico (variância Laplaciana em `BigDecimal` / inteiros para evitar envio inútil de imagens completamente chapadas/borradas).
  - **Estágio 4 — Armazenamento Isolado Fora do Webroot + Entrega Segura**:
    - Gravação exclusiva do artefato re-codificado em diretório local isolado fora do webroot (`APP_DEEP_CHART_STORAGE_DIR`, ex.: `/var/lib/cryptostocks/deep-chart/{owner_id}/{sanitized_image_key}.png`), utilizando **exclusivamente UUID gerado no servidor** (jamais o nome original enviado pelo cliente — previne *Path Traversal*).
    - Servido apenas via endpoint autenticado/escopado por `owner_id` (`GET /api/v1/deep-chart/analyses/{id}/image`) com `Content-Type: image/png`, `X-Content-Type-Options: nosniff`, `Content-Disposition: inline` e remoção física síncrona do arquivo ao executar `DELETE /api/v1/deep-chart/analyses/{id}`.
- **Rationale**: Atende rigorosamente à Clarification #1, ao `FR-018` e ao Princípio III / Gate G4 (OWASP File Upload Cheat Sheet / ASVS V12).
- **Alternatives Considered**:
  - *Confiar no `Content-Type` multipart ou extensão do arquivo*: Rejeitado — trivialmente falsificável, vulnerável a XSS via SVG e ataques poliglotas.
  - *Armazenar `BYTEA` diretamente no PostgreSQL*: Alternativa considerada, porém infla WAL, backups e memória compartilhada do PostgreSQL com imagens de até vários MB; armazenamento em volume isolado fora do webroot com chave UUID + metadados/RLS no PostgreSQL mantém o banco enxuto e rápido, com abstração `ChartImageStoragePort` pronta para S3/MinIO futuro.
  - *Permitir SVG sanitizado*: Rejeitado — SVG é XML executável com vasta superfície de XSS/SSRF e proibido explicitamente pela Constituição (Princípio III).

---

## 6. IA Multimodal Gratuita/Local no `Deep Chart` (Spring AI `2.0.2`: Gemini Free Vision + Ollama Local Vision)

- **Decision**:
  - Encapsular toda inferência de IA atrás da porta hexagonal **`AiAnalysisPort`** (`shared/port/`) implementada por `RoutingAiAnalysisAdapter` com **Spring AI `2.0.2`** (`ChatClient` fluente):
    1. **Modo Cloud Gratuito (`app.ai.provider=gemini`, padrão quando `GEMINI_API_KEY` está configurada)**: `spring-ai-starter-model-google-genai` usando **`gemini-2.5-flash`** (cota gratuita do Google AI Studio; chave armazenada exclusivamente em variável de ambiente no backend — jamais no frontend).
    2. **Modo 100% Local e Privado (`app.ai.provider=ollama`, ou fallback automático configurável `gemini-then-ollama`)**: `spring-ai-starter-model-ollama` via perfil Docker `local-ai` usando **`qwen2.5vl:7b`** (alta acurácia em OCR de eixos de preço e leitura de velas/padrões gráficos) ou **`gemma3:12b`/`gemma3:4b`** (bom suporte em PT-BR).
  - **Contrato Estruturado de Saída e Guardrails Não-Consultivos**:
    - Prompt de sistema versionado no backend exige saída JSON estruturada estrita (mapeada via `BeanOutputConverter` para Java `record` imutável) contendo:
      - `isMarketChart` (`boolean`) e `isLegible` (`boolean`) — rejeitando fotos comuns, documentos ou capturas excessivamente borradas com `REJECTED_NOT_CHART` ou `REJECTED_UNREADABLE` + orientação prática (`FR-018`);
      - `priceScaleDetected` (`boolean`) — quando `false` (eixo numérico cortado ou omitido), preenche tendência e padrões visíveis, retorna arrays vazios para preços exatos e grava `status = COMPLETED_PARTIAL_NO_SCALE` com `partialScaleNotice` transparente (`FR-016`, US4 Cenário 2);
      - `predominantTrend`, `observedPatterns[]`, `supportRegions[]` e `resistanceRegions[]` (valores numéricos como strings decimais validadas para `BigDecimal` — proibindo números inventados quando não visíveis na imagem), e `technicalSummary` em PT-BR objetivo.
    - Filtro determinístico pós-IA no domínio (`NonAdvisoryPolicyGuard`) valida e bloqueia/neutraliza qualquer verbo imperativo consultivo ("compre", "venda", "entre comprado", "alvo garantido") e anexa obrigatoriamente o campo imutável `nonAdvisoryDisclaimer` (Gate G8).
  - **Tratamento Amigável de Cota Gratuita Atingida (`Clarification #3` & `FR-016`)**:
    - Ao receber HTTP `429`/erro de cota do Gemini (ou timeout/indisponibilidade do Ollama), o sistema **persiste o registro da análise em estado `FAILED_AI_QUOTA` mantendo a imagem sanitizada salva** (preservando a pré-visualização e todo o histórico anterior) e responde com HTTP `503 Service Unavailable` RFC 9457 (`code: "AI_QUOTA_EXCEEDED"`, cabeçalho HTTP `Retry-After` e membros de extensão RFC 9457 sob `additionalProperties: true`: `analysisId`, `retryable: true`, `retryAfterSeconds`), permitindo ao usuário clicar diretamente em **"Tentar novamente"** (`POST /api/v1/deep-chart/analyses/{id}/retry`) sem reenviar o arquivo!
- **Rationale**: Garante custo zero (`Gemini Free` ou `Ollama Local`), sigilo de credenciais na camada do servidor, leitura estruturada fiel à imagem (incluindo leitura parcial sem eixo numérico) e resiliência amigável em limites de cota.
- **Alternatives Considered**:
  - *Chamar API de IA diretamente do frontend*: Rejeitado — exporia chaves de API no bundle (`VITE_*`, violação grave do Princípio III) e contornaria o pipeline seguro de upload e o Bucket4j.
  - *Fallback determinístico sintético no Deep Chart quando a cota acaba*: Rejeitado pela Clarification #3 — diferentemente de `004`/`006` (que possuem séries OHLCV numéricas para fallback determinístico), uma imagem sem visão computacional não possui dados confiáveis; o comportamento especificado é aviso amigável + preservação da pré-visualização + ação de nova tentativa.

---

## 7. Resolução Determinística de Moeda Preferencial (`USD` Padrão) e Zero Redirecionamento Acidental para `BRL`

- **Decision**:
  - Centralizar a regra de consistência de par de cotação na porta **`CurrencyPreferencePort`** (`shared/port/`, implementada pelo módulo `platform` sobre `pl_global_preference` + metadados de pares em `sh_assets`):
    - **Moeda padrão inicial**: **`USD`** em qualquer instalação limpa (`pl_global_preference.preferred_currency DEFAULT 'USD'`).
    - **Algoritmo determinístico `resolveQuotePair(symbol, marketType, preferredCurrency)`**:
      1. Se `preferredCurrency == USD`: resolve sempre o par em `USD` (ex.: `POPCAT/USD` ou `POPCATUSDT`, `NVDA/USD`), **nunca** retornando `BRL`.
      2. Se `preferredCurrency` for `BRL` ou `EUR`: verifica se o ativo possui par gráfico líquido suportado nessa moeda (`available_quote_currencies` em `sh_assets`, ex.: `PETR4` em `BRL` na B3 ou `BTC/BRL` quando explicitamente escolhido pelo usuário).
      3. Caso o ativo não possua par compatível na moeda selecionada (ex.: token cripto sem par líquido em `EUR`/`BRL` ou ação EUA), aplica automaticamente **`USD` como moeda de referência** (`resolvedCurrency = USD`, `fallbackToUsdApplied = true`) e retorna aviso explícito (`pairNotice: "Par direto em BRL indisponível para POPCAT; exibindo referência padrão em USD."`).
  - **Propagação no Frontend (`CurrencyContext` em `frontend/src/app/`)**:
    - Sincroniza na inicialização com `GET /api/v1/platform/preferences`, atualiza otimisticamente com persistência via `PUT /api/v1/platform/preferences` e injeta o parâmetro explícito `?quote=<resolvedCurrency>` em 100% dos links cruzados disparados a partir de **Social** (`FR-008`), **Notícias** (`FR-013`) e demais módulos (`Portfólio`, `Radar`, `Monitor`, `Stocks`, `Bubble`, `Análise Técnica`).
    - Em navegadores com modo privado/armazenamento restrito, como a fonte de verdade é o backend (`pl_global_preference`), as preferências seguem funcionando integralmente; caso a persistência local auxiliar de UI esteja bloqueada, exibe aviso discreto sem erros nem bloqueios (`Edge Case` de `007`).
- **Rationale**: Elimina definitivamente (0% de ocorrência, `SC-003`) o erro clássico de links externos/gráficos abrindo automaticamente pares ilíquidos em `BRL` para usuários no Brasil quando sua preferência está em `USD`.
- **Alternatives Considered**:
  - *Inferir moeda pela localidade do navegador (`navigator.language === 'pt-BR'` → `BRL`)*: Rejeitado — é exatamente a causa raiz do redirecionamento acidental para `BRL` proibida pela especificação (`FR-008`, `FR-013`, `SC-003`).
