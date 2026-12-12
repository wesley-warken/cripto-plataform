<!--
Sync Impact Report
- Version change: template (unversioned) → 1.0.0 (initial ratification)
- Modified principles: N/A (initial authoring replacing template placeholders)
- Added principles:
  - I. Monólito Modular (Spring Modulith) e Arquitetura Hexagonal (Ports & Adapters)
  - II. Precisão Financeira, Temporal e Modelagem PostgreSQL (+ TimescaleDB)
  - III. Cybersecurity by Design (OWASP ASVS / Top 10) e Prontidão para Login Futuro (NON-NEGOTIABLE)
  - IV. Sustentabilidade em Fontes 100% Gratuitas e Degradação Graciosa
  - V. Qualidade de Engenharia Java/Spring Boot, Frontend React/TS e Testes Automatizados
  - VI. Postura Estritamente Informativa e Não-Custodial (NON-NEGOTIABLE)
- Added sections:
  - Arquitetura de Referência, Stack Tecnológico e Mapa de Módulos
  - Fluxo de Engenharia, Padrões de Código e Pirâmide de Testes
  - Governance (incluindo Constitution Check Gates G1–G8, Complexity Tracking e Política de Emendas)
- Removed sections: N/A (todos os placeholders do template foram substituídos)
- Specs alignment verified (somente leitura): 001-portfolio-cripto-stocks, 002-radar-cripto,
  003-monitor-alertas, 004-stocks-inteligencia, 005-bubble-heatmap, 006-analise-tecnica-auto,
  007-social-noticias-plataforma
- Follow-up TODOs: Nenhum placeholder adiado.
-->

# BitKryn — Crypto & Stocks Unified Platform Constitution

## Core Principles

### I. Monólito Modular (Spring Modulith) e Arquitetura Hexagonal (Ports & Adapters)

O backend da plataforma **DEVE** ser implementado em **Java 25 (LTS)** com **Spring Boot** e **Spring Modulith**, estruturado como um Monólito Modular com **7 módulos de domínio** mapeados 1-a-1 às funcionalidades especificadas (`portfolio`, `radar`, `monitor`, `stocks`, `bubble`, `technicalanalysis`, `platform`) e **1 núcleo compartilhado mínimo (`shared`)** (mantendo o pacote base Java `com.cryptostocks` congelado nos artefatos de especificação).

- **Separação Hexagonal obrigatória por módulo**: cada um dos 7 módulos de domínio **DEVE** segregar estritamente três camadas internas:
  - `domain`: entidades, agregados, objetos de valor e serviços de domínio determinísticos em Java puro — **PROIBIDO** importar frameworks ou infraestrutura (`org.springframework.*`, `jakarta.persistence.*`, bibliotecas HTTP ou Jackson).
  - `application`: casos de uso, ports de entrada (`port.in`) e ports de saída (`port.out`), fronteiras transacionais e orquestração de eventos.
  - `adapter`: adaptadores de entrada e saída isolados por tecnologia (`adapter.in.web`, `adapter.in.scheduler`, `adapter.in.event`, `adapter.out.persistence`, `adapter.out.marketdata`, `adapter.out.ai`).
- **Isolamento estrito entre módulos**: é **PROIBIDO** o acoplamento direto entre tabelas SQL, entidades JPA, repositórios ou pacotes internos (`internal`) de módulos distintos, incluindo `JOIN`s SQL ou chaves estrangeiras atravessando fronteiras de módulo.
- **Comunicação inter-módulos sancionada**: toda integração entre módulos **DEVE** ocorrer exclusivamente por meio de:
  1. APIs públicas explicitamente expostas pelo `ApplicationModule` (contratos de leitura/comando estáveis); ou
  2. Eventos de domínio assíncronos e transacionais gerenciados pelo **Spring Modulith Event Publication Registry** (padrão *Transactional Outbox*), garantindo entrega confiável (ex.: conclusão do ciclo do `radar` disparando avaliação de alertas no `monitor`).
- **Núcleo compartilhado mínimo (`shared`)**: `shared` **DEVE** conter exclusivamente abstrações técnicas transversais e objetos de valor canônicos (`OwnerId`, `OwnerContextPort`, `CurrencyCode`, `MarketType`, `AssetSymbol`, `Clock` UTC, contrato de erro `ProblemDetail` e utilitários de sanitização). É **PROIBIDO** concentrar lógica de negócio de domínio em `shared`.
- **Verificação arquitetural automatizada**: todo build **DEVE** executar testes automatizados com `ApplicationModules.verify()` (Spring Modulith) e **ArchUnit**, falhando imediatamente diante de dependências cíclicas, violações de fronteira de módulo ou vazamento de framework na camada `domain`.
- **Prontidão para escala e extração futura**: a camada HTTP **DEVE** ser 100% *stateless* (proibido estado de sessão em memória), e todos os jobs/schedulers **DEVEM** ser desacoplados por módulo (com suporte a coordenação distribuída ao escalar réplicas) para permitir futura extração de qualquer módulo em microsserviço independente sem reescrita do domínio.

**Rationale**: Combinar Spring Modulith com Arquitetura Hexagonal entrega simplicidade operacional de deploy único na Fase 1, preserva fronteiras rígidas verificadas por compilação/teste entre os 7 domínios e elimina dívida estrutural para escalonamento horizontal ou extração futura.

### II. Precisão Financeira, Temporal e Modelagem PostgreSQL (+ TimescaleDB)

A persistência principal da plataforma **DEVE** utilizar **PostgreSQL**, com suporte opcional à extensão **TimescaleDB** para hipertabelas de séries temporais (candles OHLCV, snapshots de cotações, histórico cronológico de eventos `Real Time` do Monitor e curvas de rentabilidade histórica).

- **Migrações versionadas exclusivas via Flyway**: toda evolução de esquema de banco **DEVE** ser versionada em scripts **Flyway** (`V{NNN}__{modulo}_{descricao}.sql`), com validação estrita em runtime (`ddl-auto=validate`). É **PROIBIDO** utilizar `ddl-auto=update`, `create` ou `create-drop` em produção ou staging. Cada módulo **DEVE** isolar suas tabelas sob prefixo ou schema dedicado.
- **Proibição absoluta de ponto flutuante binário (NON-NEGOTIABLE)**: é **PROIBIDO** utilizar `double`, `float`, `Double`, `Float` em Java ou `DOUBLE PRECISION`/`REAL` no PostgreSQL para valores monetários, quantidades de cripto/ações, taxas de corretora, preços unitários, preços médios ponderados, lucro/prejuízo (P&L), capitalização de mercado, variações percentuais financeiras, níveis de Suporte/Resistência (Pivot Points), Preço de Virada (Supertrend) ou métricas técnicas.
  - Em Java, **DEVE-SE** utilizar `BigDecimal` com `MathContext` explícito e política de arredondamento documentada (`RoundingMode.HALF_EVEN` como padrão contábil/financeiro; `RoundingMode.HALF_UP` apenas quando explicitamente especificado em regra de exibição), preservando escala interna suficiente antes da formatação final (suportando até 8 casas decimais significativas para tokens `< $1,00`).
  - No PostgreSQL, **DEVE-SE** utilizar `NUMERIC(20,8)` para preços unitários, quantidades e níveis técnicos e `NUMERIC(28,8)` para saldos consolidados, totais aportados, volumes financeiros e capitalização de mercado.
  - Invariantes contábeis — incluindo `Saldo Atual = Total de Aportes + Lucro/Prejuízo`, dedução de taxas no aporte e **Custo Médio Proporcional** em retiradas parciais (mantendo o `Preço Médio` inalterado e abatendo `quantidade vendida × preço médio`) — **DEVEM** ser garantidas no domínio sem perda de precisão.
- **Armazenamento temporal estrito em UTC**: todos os instantes **DEVEM** ser manipulados em Java como `Instant` (com `Clock` injetável) e persistidos no PostgreSQL como `TIMESTAMPTZ` em UTC; datas civis (aportes retroativos, calendários de balanços e pregões) **DEVEM** usar `LocalDate`/`DATE`. A conversão para fuso de exibição (`America/Sao_Paulo` / BRT) ou avaliação de sessões de bolsa (`America/New_York` para NYSE/Nasdaq; `America/Sao_Paulo` para B3; 24/7 UTC para Cripto) **DEVE** ocorrer explicitamente via `ZoneId` declarado na camada de apresentação, relatórios ou calendário de sessão, jamais dependendo do fuso padrão da JVM.
- **Cache em camadas pronto para Redis**: dados frequentes e snapshots de mercado **DEVEM** utilizar **Caffeine** como cache L1 em memória (com limites de tamanho e TTL alinhados à cadência de cada módulo) exclusivamente atrás da abstração **Spring Cache** (`CacheManager`), com chaves serializáveis e namespace por módulo, garantindo promoção transparente para **Redis** na escala horizontal sem alterações na lógica de negócio.

**Rationale**: Erros binários de `double`/`float`, desvios de fuso horário entre NYSE/B3/Cripto e migrações não versionadas comprometem diretamente a confiança patrimonial e analítica do investidor.

### III. Cybersecurity by Design (OWASP ASVS / Top 10) e Prontidão para Login Futuro (NON-NEGOTIABLE)

A Fase 1 opera com acesso aberto (sem tela de login ou exigência de cadastro), mas a segurança aplicacional **DEVE** seguir rigorosamente **OWASP ASVS (Nível 2)** e **OWASP Top 10** desde o primeiro commit, mantendo a arquitetura pronta para introdução de autenticação na Fase 2 sem reescrita de esquema nem de domínio.

- **Spring Security endurecido desde o dia 1**: o Spring Security **DEVE** estar ativo desde o primeiro commit, configurando obrigatoriamente em todas as respostas HTTP:
  - `Content-Security-Policy` estrito (`default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' blob:; connect-src 'self'; object-src 'none'; frame-ancestors 'none'`, mantendo `script-src 'self'` sem `unsafe-inline`/`unsafe-eval` e permitindo estilos inline de componentes `motion`/gráficos e `blob:` no `Deep Chart`);
  - `X-Content-Type-Options: nosniff`;
  - `X-Frame-Options: DENY`;
  - `Referrer-Policy: no-referrer`;
  - `Permissions-Policy` restritiva (desabilitando recursos sensíveis do navegador);
  - `Strict-Transport-Security` (HSTS) quando servido via HTTPS.
  - **CORS** **DEVE** usar *allowlist* explícita de origens, métodos e cabeçalhos por ambiente — é **PROIBIDO** configurar `*` com credenciais.
  - **Spring Boot Actuator** **DEVE** expor exclusivamente `health` e `info` restritos a rede local/porta administrativa, mantendo endpoints sensíveis (`env`, `heapdump`, `beans`, `mappings`, `shutdown`) desabilitados em produção.
- **Fronteira explícita de titularidade (`owner_id`)**: toda entidade pertencente ao usuário — carteiras, aportes, retiradas, anotações por ativo e por lote, favoritos unificados, configurações de privacidade, alertas customizados, filtros/preferências do Monitor, preferências globais de moeda e histórico do `Deep Chart` — **DEVE** conter a coluna obrigatória `owner_id UUID NOT NULL` indexada e filtrada em 100% das consultas e mutações (prevenção estrutural contra IDOR/BOLA). A titularidade **DEVE** ser resolvida exclusivamente via `OwnerContextPort`: na Fase 1 retorna o UUID padrão configurado da instância; na Fase 2 será substituída por `Principal`/JWT/OAuth2 + **PostgreSQL Row-Level Security (RLS)** sem alterar o modelo de dados ou o domínio.
- **Zero exposição de entidades JPA e anti-Mass Assignment**: é **PROIBIDO** receber ou retornar entidades `@Entity` diretamente em Controllers REST. Toda fronteira HTTP **DEVE** utilizar Java `record` DTOs imutáveis com **Jakarta Bean Validation** obrigatória em 100% dos inputs (`@Valid`, `@NotBlank`, `@Size`, `@DecimalMin`, `@PastOrPresent`, regex estrita para tickers e parâmetros).
- **Defesa contra SQLi, XSS, SSRF e Upload Malicioso**:
  - **SQL Injection**: 100% das consultas **DEVEM** ser parametrizadas; colunas dinâmicas de ordenação (`ORDER BY`) **DEVEM** ser validadas por *allowlist* estrita de enums/identificadores permitidos.
  - **XSS e Sanitização**: textos livres (anotações, nomes de carteiras, nomes e descrições de alertas) **DEVEM** ser validados, rejeitando caracteres de controle inválidos e neutralizando marcações executáveis antes da persistência e da exibição.
  - **SSRF**: todo cliente HTTP de saída **DEVE** restringir destinos por *allowlist* explícita de domínios/hosts de fontes gratuitas aprovadas, aplicar timeouts rígidos, desabilitar redirecionamentos HTTP automáticos e **NUNCA** aceitar URLs ou hosts fornecidos pelo usuário.
  - **Upload Seguro no `Deep Chart`**: todo envio de imagem **DEVE** impor limite rígido `<= 10 MB`, verificar *magic bytes* reais (permitindo exclusivamente PNG, JPEG e WebP válidos — jamais confiando em extensão ou `Content-Type`), bloquear absolutamente SVG, HTML e payloads executáveis, validar limites de dimensões em pixels (anti-*decompression bomb*), re-codificar a imagem removendo integralmente metadados EXIF/XMP/IPTC e persistir fora do webroot com identificador UUID gerado pelo servidor.
- **Rate Limiting, Segredos, Logs e Erros Seguros**:
  - Endpoints públicos e custosos (especialmente `Deep Chart`, sínteses sob demanda de IA em `004`/`006` e buscas sob demanda de tickers em `004`) **DEVEM** ser protegidos com **Bucket4j**.
  - Segredos (chaves de APIs gratuitas, credenciais de banco, configuração de IA) **DEVEM** existir exclusivamente em variáveis de ambiente ou cofre de segredos — **PROIBIDO** versionar em Git, em `application.yml` ou expor em código frontend (`VITE_*`).
  - Logs estruturados **DEVEM** mascarar dados sensíveis, sanitizar quebras de linha (anti-*Log Injection*) e propagar *correlation ID*.
  - Todos os erros HTTP **DEVEM** ser tratados de forma centralizada segundo **RFC 9457 (`ProblemDetail`)**, **PROIBINDO** vazamento de stack traces, SQL, nomes de classes ou detalhes internos ao cliente.
  - Pipelines de build **DEVEM** incluir verificação periódica de vulnerabilidades em dependências (**OWASP Dependency-Check** / `npm audit`) e geração de **SBOM (CycloneDX)**.

**Rationale**: Mesmo em uso sem login na Fase 1, a aplicação consome APIs externas, recebe uploads de imagens e armazena dados financeiros privados; construir segurança defensiva e `owner_id` desde a fundação impede vulnerabilidades críticas e elimina migrações destrutivas na Fase 2.

### IV. Sustentabilidade em Fontes 100% Gratuitas e Degradação Graciosa

A plataforma **DEVE** operar integralmente sobre **fontes públicas e gratuitas** de dados de mercado, notícias, comunidades abertas e inteligência artificial (cota gratuita ou execução local), sem exigir assinaturas pagas para funcionar em conformidade com as 7 especificações.

- **Universos e cadências sustentáveis**: a coleta **DEVE** respeitar os universos e cadências aprovados em lote escalonado:
  - **Cripto**: Top 250 por capitalização de mercado (preservando stablecoins como sinal heurístico *risk-off*); atualização de cotações do Portfólio a cada 60s; indicadores do Radar e avaliação do Monitor a cada 5 min; cabeçalho macro a cada 15 min; Bubble a cada 30 min; lote diário determinístico da Análise Técnica às 07:00 (24/7).
  - **Ações EUA**: Top 200 monitoradas continuamente + busca sob demanda de qualquer ticker no `Detalhe da Ação`; cotações e eventos do dia a cada 15 min durante o pregão regular; fundamentalistas, insiders, ETFs, dividendos e short interest diariamente; Fundos 13F trimestralmente; Bubble a cada 30 min; lote diário da Análise Técnica às 07:00 em dias úteis com pregão EUA.
  - **Mercado B3**: Top 100 ações mais líquidas da B3 em cadência de 30 min no `Bubble`, com calendário de pregão independente.
  - **Social e Notícias**: fontes públicas gratuitas de tendências e comunidades abertas a cada 30 min, com degradação parcial graciosa frente a bloqueios regionais ou restrições de redes externas (ex.: X/Twitter).
- **Resiliência obrigatória via Resilience4j**: toda chamada externa **DEVE** ser protegida por **Resilience4j** combinando `CircuitBreaker`, `TimeLimiter`, `Retry` (apenas para falhas transitórias idempotentes, com *exponential backoff + jitter* e respeito a `Retry-After`) e `Bulkhead`/`RateLimiter` calibrados com folga dentro das cotas gratuitas.
- ***Stale-While-Revalidate* e Fallback Determinístico**:
  - Diante de limite temporário, timeout ou falha de provedor, o sistema **DEVE** preservar e servir a última leitura válida conhecida com timestamp explícito de atualização, isolando o aviso de indisponibilidade apenas ao bloco, indicador ou subvisão afetada (nunca derrubando outros módulos nem apagando dados válidos).
  - Em sínteses textuais de IA (`004` Detalhe/Aceleração/Relatórios diários e `006` comentários técnicos sob demanda mantidos em cache durante o lote do dia), **DEVE** existir **fallback automático determinístico estruturado** ancorado exclusivamente nos números reais apurados, garantindo operação contínua sem jamais inventar valores. No `Deep Chart` (`007`), o atingimento temporário de cota gratuita **DEVE** exibir aviso amigável com botão de nova tentativa preservando pré-visualização e histórico.
  - Lotes diários (`006`) **DEVEM** ser publicados atomicamente: manter o último lote válido visível até que o novo lote esteja 100% concluído.
- **Reuso centralizado sem chamadas externas duplicadas**: módulos consumidores (`monitor`, `bubble`, `technicalanalysis`, `portfolio`) **DEVEM** consumir dados já ingeridos pelos módulos proprietários (`radar` para Top 250 Cripto; `stocks` para Top 200 EUA) via APIs públicas/eventos Spring Modulith. É **PROIBIDO** realizar chamadas HTTP redundantes às mesmas fontes gratuitas para os mesmos universos em múltiplos módulos.

**Rationale**: Operar 7 módulos analíticos sem custo de licenciamento de dados só é viável com ingestão centralizada, cadência disciplinada, controle estrito de cotas e degradação previsível.

### V. Qualidade de Engenharia Java/Spring Boot, Frontend React/TS e Testes Automatizados

Todo código entregue — backend e frontend — **DEVE** seguir padrões modernos, tipagem forte, contratos explícitos e verificação automatizada em pirâmide completa de testes.

- **Padrões Backend (Java LTS + Spring Boot)**:
  - Uso idiomático de Java moderno: `record` para DTOs/Value Objects/eventos, `sealed interface` para estados finitos e resultados tipados, *pattern matching* exaustivo e tratamento explícito de nulos/`Optional` (proibido `Optional` em campos ou parâmetros).
  - **Injeção de dependência exclusivamente por construtor**: é **PROIBIDO** `@Autowired` em campos (*field injection*).
  - **Controllers enxutos**: zero lógica de negócio em `adapter.in.web`; Controllers apenas validam DTOs (`@Valid`), delegam para `port.in` e retornam respostas tipadas.
  - **Gestão transacional disciplinada**: fronteiras `@Transactional` residem exclusivamente na camada `application`; consultas **DEVEM** usar `@Transactional(readOnly = true)` por padrão; transações de banco **NUNCA** podem envolver chamadas HTTP externas ou chamadas de IA.
- **Padrões Frontend (React + TypeScript + Vite + Tailwind CSS)**:
  - **TypeScript em modo `strict`** (`strict: true`, proibindo `any` implícito ou explícito sem justificativa).
  - **Contratos OpenAPI 3.1 tipados**: a comunicação frontend-backend **DEVE** derivar de contratos OpenAPI 3.1 versionados no backend, garantindo sincronismo entre DTOs, enums e erros `ProblemDetail`.
  - **Segurança e robustez de interface**: é **PROIBIDO** `dangerouslySetInnerHTML`, `innerHTML` ou injeção de HTML não sanitizado; validação visual de formulários deve espelhar as restrições do backend; requisições concorrentes em filtros/seletores rápidos (ex.: `Bubble`, `Radar`) **DEVEM** cancelar ou descartar respostas obsoletas; a moeda preferencial (`USD` padrão, `BRL`, `EUR`) **DEVE** ser preservada consistentemente na navegação cruzada sem redirecionamentos acidentais para `BRL`.
  - **Responsividade e acessibilidade**: todas as telas **DEVEM** operar de forma responsiva em Desktop e Mobile (retrato/paisagem sem rolagem horizontal indesejada), oferecer navegação por teclado (incluindo `ESC` para fechar tela cheia) e acompanhar codificações de cor com sinais/textos explícitos.
- **Pirâmide de Testes Obrigatória**: nenhuma feature ou alteração pode ser considerada concluída sem cobertura automatizada nos níveis aplicáveis:
  1. **Unitários de domínio** (JUnit 5 + AssertJ): precisão `BigDecimal`, Custo Médio Proporcional, deduções de taxa, RSI (`<30`, `30–70`, `>70`), Supertrend (inclusive empate), Volume de Atenção (`>= 2×`), Pivot Points (`S1–S3`/`R1–R3`), validação de contradições em lógica AND e fallback determinístico.
  2. **Integração real** (**Testcontainers + PostgreSQL** + Flyway): migrações reais, colunas `NUMERIC`/`TIMESTAMPTZ`, isolamento de `owner_id` e publicação/consumo de eventos Spring Modulith (proibido substituir validação real por banco em memória incompatível como H2).
  3. **Contrato REST e Segurança** (`MockMvc` / Spring Security Test): cabeçalhos de segurança, validação `@Valid`, erros RFC 9457 sem stack trace, sanitização contra XSS/SQLi, bloqueio de uploads inválidos/SVG/>10MB/magic bytes falsos e rate limiting (`429`).
  4. **Arquiteturais** (`Spring Modulith` + `ArchUnit`): fronteiras de módulo, pureza do domínio e regras de engenharia.
  5. **Frontend** (`tsc --noEmit` + Vitest + Testing Library): tipagem estrita, formatação financeira/moeda, filtros encadeados, estados vazios e degradação graciosa.

**Rationale**: Disciplina de tipos, contratos formais e testes reais com PostgreSQL reduzem regressões financeiras e de segurança e aceleram entregas paralelas entre módulos.

### VI. Postura Estritamente Informativa e Não-Custodial (NON-NEGOTIABLE)

A plataforma existe exclusivamente como ambiente informacional e analítico de apoio à decisão autônoma do usuário, sendo **estritamente não-consultiva e não-custodial**.

- **Proibição de recomendações de investimento**: nenhum módulo, tela, alerta, tooltip, pontuação numérica (`Aceleração` 0–100), relatório diário (`Pré-Mercado`/`Fechamento`), comentário técnico ou leitura de `Deep Chart` **PODE** emitir recomendações explícitas ou imperativas de compra, venda, entrada, saída ou alocação.
- **Avisos não-consultivos obrigatórios**: toda tela analítica, síntese de IA, painel de sentimento, leitura de `Deep Chart` e detalhamento institucional (incluindo defasagem trimestral explícita em `Fundos 13F`) **DEVE** apresentar aviso visível declarando caráter estritamente informativo. Prompts de IA e geradores determinísticos **DEVEM** proibir linguagem prescritiva e proibir a criação de dados numéricos não observados na fonte.
- **Escopo 100% não-custodial**: a plataforma **NÃO** executa ordens em corretoras ou bolsas, **NÃO** custodia criptoativos, recursos financeiros ou chaves privadas, e **NÃO** coleta nem armazena credenciais ou API keys de corretoras externas nesta versão. A sincronização automatizada de compras recorrentes (DCA) com corretoras está explicitamente fora de escopo; todo registro do Portfólio é exclusivamente manual.

**Rationale**: Preserva a conformidade regulatória e ética do produto, protege os usuários contra automação ou custódia indevida e elimina toda a superfície de risco associada ao armazenamento de chaves de corretoras.

## Arquitetura de Referência, Stack Tecnológico e Mapa de Módulos

### Stack Tecnológico Oficial

| Camada | Tecnologia Aprovada | Papel e Restrição Principal |
| --- | --- | --- |
| Backend Runtime | **Java 25 (LTS)** + **Spring Boot 4.1.3** | Linguagem e framework principal do Monólito Modular (Boot 3.5 EOL em 2026) |
| Modularização | **Spring Modulith 2.1.2** + **ArchUnit 1.5.1** | Fronteiras de domínio, Event Publication Registry e testes arquiteturais |
| Persistência | **PostgreSQL 18** (+ **TimescaleDB 2.31.2**) + **Flyway 13.13.0** | Base única da instância; `NUMERIC(20,8)`/`NUMERIC(28,8)`; `TIMESTAMPTZ`; migrações versionadas (`V001`–`V079`) |
| Cache | **Caffeine 3.3.1** via **Spring Cache** (Redis-ready) | Cache L1 delimitado por módulo/TTL, pronto para L2 Redis |
| Segurança | **Spring Security 7** + **Bucket4j 8.22.0** + **Jakarta Validation** | Hardening OWASP ASVS L2, headers estritos, `OwnerContextPort` + RLS, rate limiting e sanitização |
| Resiliência & IA | **Resilience4j 2.4.0** + **Spring AI 2.0.2** | CircuitBreaker, TimeLimiter, Retry (backoff+jitter), Bulkhead/RateLimiter e IA gratuita/local com fallback determinístico |
| Contratos API | **OpenAPI 3.1** + **RFC 9457 (`ProblemDetail`)** | Contratos tipados para o frontend e erros padronizados sem vazamento interno |
| Frontend | **React 19.3.1** + **TypeScript 7.0.2 (`strict`)** + **Vite 8.4.0** + **Tailwind CSS 4.3.5** | SPA responsiva Desktop/Mobile sem `dangerouslySetInnerHTML`, com Lightweight Charts 5.3 e D3-force 3.0 |
| Testes & Supply Chain | **JUnit 5**, **AssertJ**, **Testcontainers 2.0.5**, **MockMvc**, **Vitest 5.1.2**, **OWASP Dependency-Check 13.0.0**, **CycloneDX** | Pirâmide completa de testes e verificação contínua de CVEs/SBOM |

### Mapa Canônico de Módulos (7 Domínios + `shared`)

| Spec | Módulo Spring Modulith | Prefixo DB / Faixa Flyway | Universo & Cadência Gratuita | Integrações Inter-Módulos Permitidas (DAG Acíclico) |
| --- | --- | --- | --- | --- |
| `001-portfolio-cripto-stocks` | `portfolio` | `pf_*` (`V010`–`V019`) | Cotações a cada 60s (Cripto + EUA); dados manuais ilimitados | `allowedDependencies = {"shared", "radar :: api", "stocks :: api"}`; usa `FavoritePort` (`shared`) e `CurrencyPreferencePort` (`shared`, DIP) |
| `002-radar-cripto` | `radar` | `rd_*` (`V020`–`V029`) | Top 250 Cripto (5 min indicadores / 15 min macro); Pivot Points diários | `allowedDependencies = {"shared"}`; proprietário da ingestão Top 250 Cripto; publica `RadarCycleCompletedEvent` e expõe `radar :: api` |
| `003-monitor-alertas` | `monitor` | `mn_*` (`V030`–`V039`) | Top 250 Cripto sincronizado ao ciclo de 5 min (reuso total) | `allowedDependencies = {"shared", "radar :: api"}`; consome `RadarCycleCompletedEvent` e `RadarSnapshotQueryPort`; 0 chamadas externas próprias |
| `004-stocks-inteligencia` | `stocks` | `st_*` (`V040`–`V049`) | Top 200 EUA + busca sob demanda (15 min pregão / diária / trimestral 13F) | `allowedDependencies = {"shared"}`; proprietário da ingestão Top 200 EUA; expõe `stocks :: api`; usa `AiAnalysisPort` (`shared`) + fallback determinístico |
| `005-bubble-heatmap` | `bubble` | `bb_*` (`V050`–`V059`) | Top 250 Cripto (`radar`), Top 200 EUA (`stocks`), Top 100 B3 (próprio) — 30 min | `allowedDependencies = {"shared", "radar :: api", "stocks :: api"}`; proprietário apenas da ingestão Top 100 B3 e calendários de pregão |
| `006-analise-tecnica-auto` | `technicalanalysis` | `ta_*` (`V060`–`V069`) | Lote diário determinístico 07:00 (Top 250 Cripto 24/7 + Top 200 EUA dias úteis) | `allowedDependencies = {"shared", "radar :: api", "stocks :: api"}`; comentário sob demanda via `AiAnalysisPort` (`shared`) + cache + fallback determinístico |
| `007-social-noticias-plataforma` | `platform` | `pl_*` (`V070`–`V079`) | Preferências globais; Social & Notícias (30 min fontes públicas); Deep Chart sob demanda (`<= 10 MB`) | `allowedDependencies = {"shared"}`; implementa `CurrencyPreferencePort` (`shared`, DIP); isola upload seguro 4 etapas e IA multimodal |
| Transversal | `shared` | `sh_*` (`V001`–`V009`) | Infraestrutura transversal (`event_publication`, `sh_user_favorites`, `sh_fx_rates`, `sh_asset_directory`) | Módulo aberto (`OPEN`): `OwnerContextPort`, `FavoritePort`, `CurrencyPreferencePort`, `AiAnalysisPort`, `SafeHttpClientPort`, `TextSanitizerPort`, `FxRatePort`, `AssetDirectoryPort`, `Clock` UTC e `ProblemDetail` |

### Contrato de Evolução de Identidade (Fase 1 → Fase 2)

1. **Fase 1 (atual)**: acesso aberto sem tela de login; `OwnerContextPort` retorna o UUID determinístico padrão configurado na instância; todas as tabelas pessoais persistem `owner_id UUID NOT NULL` e filtram por `owner_id` em toda leitura/escrita.
2. **Fase 2 (autenticação futura)**: substituição do adaptador de `OwnerContextPort` por resolução via `SecurityContext`/`Principal` (JWT/OAuth2/OIDC) e habilitação opcional de **PostgreSQL Row-Level Security (RLS)** usando a mesma coluna `owner_id`, sem migração destrutiva de esquema nem alteração nas camadas `domain` e `application`.

## Fluxo de Engenharia, Padrões de Código e Pirâmide de Testes

### Estrutura Hexagonal Padrão por Módulo

```text
backend/src/main/java/com/cryptostocks/<modulo>/
├── api/                    # Contratos públicos do ApplicationModule (DTOs record, queries, eventos públicos)
├── domain/                 # Entidades, Value Objects, regras determinísticas (ZERO Spring/JPA/HTTP)
├── application/
│   ├── port/in/            # Casos de uso (interfaces de entrada)
│   ├── port/out/           # Portas de persistência, mercado, IA e relógio
│   └── service/            # Implementações @Transactional dos casos de uso
└── adapter/
    ├── in/web/             # Controllers REST, DTOs record de request/response (@Valid)
    ├── in/scheduler/       # Jobs desacoplados por módulo (quando aplicável)
    ├── in/event/           # Listeners Spring Modulith (@ApplicationModuleListener)
    ├── out/persistence/    # Entidades JPA separadas do domínio, Spring Data repos, mappers
    ├── out/marketdata/     # Clientes HTTP gratuitos com Resilience4j + allowlist SSRF
    └── out/ai/             # Provedores IA gratuitos/locais + fallback determinístico obrigatório
```

### Diretrizes Operacionais de Qualidade

- **API-First e OpenAPI 3.1**: toda rota REST sob `/api/v1/<modulo>/**` **DEVE** ser documentada via OpenAPI 3.1 com esquemas de entrada, saída e erros `ProblemDetail` (RFC 9457), servindo de fonte única para geração de tipos no frontend React/TypeScript.
- **Segurança de Builds e Dependências**: cada pipeline de integração contínua **DEVE** executar compilação estrita, pirâmide completa de testes (incluindo `ApplicationModules.verify()`, `ArchUnit` e `Testcontainers`), `tsc --noEmit`, testes frontend e varredura de vulnerabilidades (**OWASP Dependency-Check** + geração de **SBOM CycloneDX**), bloqueando merge em caso de falha de testes ou CVEs críticos/altos sem mitigação documentada.
- **Revisão Orientada a Invariantes**: revisões de código **DEVEM** inspecionar explicitamente ausência de `double`/`float`, presença de `owner_id` em consultas de dados do usuário, ausência de `@Entity` nas bordas HTTP, presença de `Resilience4j` em chamadas externas, ausência de `dangerouslySetInnerHTML` e preservação do aviso não-consultivo.

## Governance

Esta Constituição prevalece sobre práticas informais, atalhos locais ou decisões isoladas de implementação. Todos os planos de implementação (`/speckit-plan`), especificações técnicas, tarefas e pull requests **DEVEM** comprovar aderência explícita aos 6 Princípios e aos 8 Portões de Conformidade (*Constitution Check Gates*) abaixo.

### Constitution Check Gates (Obrigatórios em Todo `/speckit-plan`)

Todo arquivo `plan.md` **DEVE** avaliar os portões **G1–G8** antes da Fase 0 (pesquisa) e revalidá-los ao final da Fase 1 (design):

- **G1 — Fronteiras Modulares e Pureza Hexagonal (Princípio I)**: O design respeita o mapeamento 1-a-1 dos 7 módulos + `shared`, mantém `domain` livre de frameworks (`Spring`/`JPA`/`HTTP`), evita qualquer acoplamento direto a tabelas/repositórios de outros módulos (comunicando-se apenas via API pública de módulo ou eventos Spring Modulith) e inclui testes `ApplicationModules.verify()` e `ArchUnit`?
- **G2 — Precisão Financeira, Temporal e Modelagem PostgreSQL/Flyway (Princípio II)**: O design elimina completamente `double`/`float`, adota `BigDecimal` com `RoundingMode` explícito e `NUMERIC(20,8)`/`NUMERIC(28,8)`, persiste timestamps em UTC (`Instant`/`TIMESTAMPTZ`), versiona o schema exclusivamente via scripts Flyway (`V{NNN}__...`) e aplica cache Caffeine via Spring Cache pronto para Redis?
- **G3 — Fronteira de Titularidade (`owner_id`) e Prontidão para Login (Princípio III)**: Toda entidade de usuário criada ou alterada inclui `owner_id UUID NOT NULL` indexado e filtrado em 100% das consultas/mutações via `OwnerContextPort`, mantendo acesso aberto sem tela de login na Fase 1 e prontidão sem reescrita para JWT/OAuth2 + RLS na Fase 2?
- **G4 — Hardening OWASP ASVS, Zero JPA na API e Segurança de I/O (Princípio III)**: O plano aplica Spring Security + cabeçalhos estritos (CSP, `nosniff`, `DENY`, `Referrer-Policy`, `Permissions-Policy`, HSTS), CORS com allowlist, Actuator restrito, DTOs `record` imutáveis com `@Valid`, consultas parametrizadas + allowlist de `ORDER BY`, sanitização anti-XSS, proteção anti-SSRF (allowlist de hosts sem redirects), upload seguro (`<= 10 MB`, *magic bytes*, re-codificação sem EXIF, bloqueio SVG quando aplicável), Bucket4j, segredos fora do código/Git e erros RFC 9457 (`ProblemDetail`)?
- **G5 — Fontes 100% Gratuitas, Reuso Centralizado e Degradação Graciosa (Princípio IV)**: Todas as fontes de dados e IA são 100% gratuitas ou locais, respeitam os universos e cadências aprovados (Top 250 Cripto, Top 200 EUA, Top 100 B3), reutilizam dados de módulos proprietários sem chamadas externas duplicadas e aplicam Resilience4j + *stale-while-revalidate* + fallback determinístico de IA?
- **G6 — Engenharia Java/Spring Boot, Frontend React/TS e Contratos OpenAPI 3.1 (Princípio V)**: O plano garante Java moderno (`record`, `sealed interface`, injeção por construtor sem `@Autowired` em campos, `@Transactional(readOnly = true)` em leituras, Controllers sem regra de negócio), Frontend React + TypeScript `strict` + Vite + Tailwind sincronizado por OpenAPI 3.1 sem `dangerouslySetInnerHTML`, com consistência de moeda (`USD` padrão) e responsividade Desktop/Mobile?
- **G7 — Pirâmide de Testes e Verificação de Supply Chain (Princípio V)**: O plano prevê testes unitários de domínio (`BigDecimal` e regras determinísticas), testes de integração reais com Testcontainers (PostgreSQL + Flyway), testes de contrato/segurança (`MockMvc`/headers/validação/sanitização/upload/rate limit), testes arquiteturais (`Spring Modulith` + `ArchUnit`), testes frontend (`tsc`/`Vitest`) e checagem de CVEs/SBOM?
- **G8 — Postura Estritamente Informativa e Não-Custodial (Princípio VI)**: O plano garante avisos explícitos não-consultivos em todas as superfícies analíticas/IA, proíbe linguagem imperativa de compra/venda ou números inventados, mantém postura 100% não-custodial e não armazena chaves de corretoras (DCA automático fora de escopo)?

### Gestão de Exceções (`Complexity Tracking`)

- Qualquer necessidade justificada de desvio técnico em um plano **DEVE** ser registrada explicitamente na tabela `Complexity Tracking` do respectivo `plan.md`, detalhando o desvio, o motivo objetivo e por que a alternativa aderente foi descartada.
- Os requisitos marcados como **(NON-NEGOTIABLE)** — Princípio III (Cybersecurity by Design e `owner_id`), Princípio VI (Postura Informativa e Não-Custodial) e a proibição de `double`/`float` no Princípio II — **NÃO** admitem exceção via `Complexity Tracking`; qualquer alteração exige emenda formal desta Constituição.

### Política de Versionamento e Procedimento de Emendas

- **Versionamento Semântico (`MAJOR.MINOR.PATCH`)**:
  - `MAJOR`: remoção ou redefinição retroincompatível de princípio ou portão de governança (`G1–G8`).
  - `MINOR`: adição de novo princípio, módulo, portão de conformidade ou expansão normativa material.
  - `PATCH`: clarificações redacionais, ajustes terminológicos ou refinamentos sem alteração normativa.
- **Processo de Emenda**: toda proposta de alteração **DEVE** ser documentada com motivação técnica, avaliação de impacto nos 7 módulos e nos planos ativos em `specs/001`–`007`, plano de migração quando aplicável, atualização da versão e da data `Last Amended`, e aprovação explícita do responsável pelo projeto antes da ratificação.

**Version**: 1.0.0 | **Ratified**: 2026-11-26 | **Last Amended**: 2026-11-26
