# BitKryn — Design System & UI/UX Specification (`DESIGN.md`)

> **Produto**: **BitKryn** (`Kr · 36`) — *Crypto & Stocks Intelligence*
> **Direção Estética**: *Obsidian Precision & Krypton Emerald* (Dark padrão) · *Porcelain & Emerald* (Light nativo)
> **Classificação**: `page-type: software` · `site-kind: software` · `trade: fintech` · `data-radius="precision"` (`6 / 10 / 12px`) · **Modos de Superfície**: `Operate` (App Web `frontend/src/features/*`) e `Persuade` (Site institucional / Landing)
> **Stack Frontend**: React `19.3.1` · TypeScript `7.0.2` (`strict: true`) · Vite `8.4.0` · Tailwind CSS `4.3.5` (`@tailwindcss/vite`) · React Router `8.5.3` · TanStack Query `5.108.4` · TanStack Table `8.21.3` · TradingView Lightweight Charts `5.3.0` · D3-force `3.0` · Ícones SVG `lucide-react` (`1.82.0`, `strokeWidth: 1.5`) · Movimento CSS [`transitions.dev`](https://transitions.dev/) (`transitions-dev@0.3.0`, Free Tier) · Componentes Interativos [`reactbits.dev`](https://reactbits.dev/) (`TS-TW` via `shadcn`/`jsrepo` + `motion` `14.14.0`)
> **Governança**: [constitution.md](.specify/memory/constitution.md) (`G1`–`G8`) · [AGENTS.md](AGENTS.md)

---

## 1. Governança das 3 Skills de Design (Sem Conflito)

Este arquivo é a **Fonte Única da Verdade** visual da **BitKryn** — pronto para orientar tanto a prototipação visual (Google Stitch) quanto a implementação em código (`/speckit-implement`). Qualquer regra definida aqui prevalece sobre padrões genéricos das skills instaladas em `.agents/skills/`:

| Superfície / Momento | Modo | Skill Obrigatória | Escopo de Atuação |
|---|---|---|---|
| **Site institucional / Landing page** | `Persuade` | [.agents/skills/taste-skill/SKILL.md](.agents/skills/taste-skill/SKILL.md) (`tasteskill 2.5.1`) | Direção de arte anti-slop, 1 seção por tela, margens simétricas, copy objetiva, cenários arquiteturais contidos (`DotGrid-TS-TW` / `Beams-TS-TW`) e *Finish Gate* no Chrome (`copy-lint.mjs`, `consistency.mjs`, `check.mjs`, `perf.mjs`, `gate.mjs`). |
| **Telas do app / Dashboards / Tabelas / Formulários** (`001`–`007`) | `Operate` | [.agents/skills/ui-ux-pro-max/SKILL.md](.agents/skills/ui-ux-pro-max/SKILL.md) (`ui-ux-pro-max`) | Arquitetura de informação financeira densa, tabelas ordenáveis responsivas, filtros encadeados sem corte, formulários com validação RFC 9457, acessibilidade WCAG 2.1 AA, gráficos acessíveis e boas práticas React `19`. |
| **Auditoria, crítica e polimento pré-entrega** | `Operate` & `Persuade` | [.agents/skills/impeccable/SKILL.md](.agents/skills/impeccable/SKILL.md) (`impeccable`) | Revisão óptica, piso de acabamento (*craft floor*), superfícies nativas do navegador, 7 estados interativos completos e refinamentos (`audit`, `critique`, `polish`, `harden`, `clarify`, `adapt`). |

---

## 2. Identidade da Marca & Princípios Anti-Slop

### 2.1 Marca — `BitKryn` (`Kr · 36`)
- **Conceito**: Inspirado no elemento químico **Criptônio (`Kr`, nº atômico `36`)** — gás nobre empregado em padrões ópticos de alta precisão — traduzido em um terminal analítico contemporâneo de alta legibilidade, nitidez arquitetural e zero ruído para Cripto, Ações EUA e B3 (referência de acabamento: Kraken Pro, Koyfin, Linear, Raycast e TradingView).
- **Wordmark & Monograma**: `BitKryn` em `Plus Jakarta Sans` (`20px`, peso `600`, tracking `-0.025em`) acompanhado do badge técnico `Kr` (`6px` radius, borda `1px` em `--action` ou `--line-strong`, preenchimento `--action-tint`, `Kr` em `JetBrains Mono` peso `600`; micro-número `36` exibido apenas em tamanhos `>= 32px`).
- **Logos de terceiros e ativos**: Ícones oficiais de ativos (BTC, ETH, SOL, NVDA, AAPL, PETR4, etc.) mantêm suas cores autênticas — nunca redesenhados nem tingidos em monocromático.
- **Ícones de UI**: Exclusivamente SVGs vetoriais de uma única família (`lucide-react@1.82.0`, traço uniforme `1.5px`). **Proibido usar emojis ou glifos Unicode** (`★`, `👁`, `☀`, `🌙`, `▾`) no lugar de ícones na interface real; qualquer componente copiado do `reactbits.dev` que importe outra biblioteca de ícones (ex.: `AnimatedList-TS-TW` com `@hugeicons`) **DEVE** ter seus ícones convertidos para `lucide-react`.

### 2.2 Piso de Acabamento & Proibições Absolutas (*Anti-Slop* + *Craft Floor*)
- **90–95% de interface neutra em obsidiana/porcelana**: o protagonismo visual pertence aos números, sparklines, gráficos OHLC e variações reais de mercado; o accent **Krypton Emerald (`#10B981`)** marca exclusivamente ação primária, aba ativa, foco de teclado e filtro ativo.
- **Zero violeta ou lavanda (`OKLCH 270°–330°` estritamente banido)**: proibido em fundos, gradientes, bordas, sombras, badges, shaders ou cartões de IA. Blocos analíticos e de IA (`004`, `006`, `007`) utilizam superfície neutra elevada + borda `1px` + selo em **Krypton Ice Cyan (`#38BDF8` dark / `#0369A1` light)** (`Leitura IA` / `Resumo determinístico`), mantendo separação visual limpa entre sinais direcionais (`Alta`/`Baixa`) e contexto analítico.
- **Profundidade tátil limpa (sem *ghost cards*)**: a hierarquia de camadas é declarada por degraus de luminância (`--bg-canvas` → `--bg-surface` → `--bg-elevated`), hairlines nítidos (`rgba(255, 255, 255, 0.08)`) e bisel interno superior sutil (`inset 0 1px 0 rgba(255, 255, 255, 0.05)`) — nunca sombras difusas pesadas ou glow neon excessivo.
- **Proibições absolutas de clichês**:
  - Proibido *eyebrow/kicker* acima de títulos (o título se sustenta sozinho).
  - Proibido barra lateral colorida grossa em caixas arredondadas (`border-l-4`); usar borda completa `1px`, tinta translúcida `--action-tint`/`--accent-info-tint` ou selo inicial compacto.
  - Proibido `backdrop-blur`/glassmorphism na navbar, texto com gradiente, neon glows saturados, sombras duras neobrutalistas, fade-in de scroll em cards/linhas de tabela, tilt 3D, carrosséis e abas cronometradas.
  - Proibido aninhar mais de **2 níveis de caixas** (nunca card dentro de card dentro de card).
  - Proibido modal por preguiça: priorizar painéis inline, drawers (`panel-reveal`) e divulgação progressiva (`card-resize` / `accordion`); reservar modais (`modal`) para interrupções reais (confirmação destrutiva, formulário focado de aporte/retirada ou gráfico inline `/inline-chart`).
- **Postura estritamente informativa e não-custodial (`G8`)**: zero botões de compra/venda ou execução de ordens; copy objetiva em *sentence case*, botões no padrão **verbo + objeto** (`Registrar aporte`, `Registrar retirada`, `Criar alerta`, `Gerar leitura`) e `NonAdvisoryNotice` visível.

---

## 3. Paleta de Cores, Geometria & Superfícies Nativas do Navegador

Todos os pares de texto e controles foram verificados matematicamente para **WCAG 2.1 AA** (`>= 4.5:1` em texto normal e botões; `>= 7:1` AAA na tinta primária) e **zero matiz em `OKLCH 270°–330°`**.

### 3.1 Dark Mode (Padrão — *Obsidian Precision & Krypton Emerald*)

| Papel Semântico | Token CSS | Valor | Contraste / Uso |
|---|---|---|---|
| **Canvas principal** | `--bg-canvas` | `#090C12` | Fundo global em carbono obsidiana profundo (nunca `#000000`) |
| **Superfície / Painéis** | `--bg-surface` | `#10151F` | Navbar fixa, barra de filtros, painéis, cards base, sidebars |
| **Superfície elevada** | `--bg-elevated` | `#161E2B` | Popovers, dropdowns, drawers, modais, hover de linha |
| **Hairline (`1px`)** | `--line` | `rgba(255, 255, 255, 0.08)` | Divisores de tabela, contornos estruturais de painéis |
| **Borda forte (input/ativo)** | `--line-strong` | `rgba(255, 255, 255, 0.16)` | Campos de formulário, botão secundário, contorno de foco hover |
| **Bisel superior sutil** | `--edge-highlight` | `inset 0 1px 0 rgba(255, 255, 255, 0.05)` | Acabamento óptico tátil no topo de cards e painéis elevados |
| **Tinta primária (`17.87:1`)** | `--ink` | `#F1F5F9` | Títulos, valores financeiros, texto de leitura (AAA em todas as superfícies) |
| **Tinta secundária (`7.63:1`)** | `--muted` | `#94A3B8` | Rótulos `13px`, cabeçalhos `<th>`, timestamps, metadados (`>= 6.53:1` em elevado) |
| **Accent primário (Emerald)** | `--action` | `#10B981` | **Krypton Emerald** — aba ativa, botão `Filtro` ativo, CTA primário, ring de foco (`7.72:1` vs canvas) |
| **Hover do accent** | `--action-hover` | `#34D399` | Hover de CTA primário e links destacados (`10.18:1` vs canvas) |
| **Tinta translúcida Emerald** | `--action-tint` | `rgba(16, 185, 129, 0.14)` | Preenchimento sutil de aba ativa, chip selecionado e `SpotlightCard` |
| **Texto sobre `--action`** | `--action-ink` | `#04120C` | Contraste `7.55:1` sobre `#10B981` e `9.96:1` sobre `#34D399` |
| **Accent analítico (Ice Cyan)** | `--accent-info` | `#38BDF8` | **Krypton Ice Cyan** — badges não-direcionais, `Leitura IA`, foco analítico (`9.14:1` vs canvas; borda/alt `#0EA5E9`) |
| **Tinta translúcida Ice Cyan** | `--accent-info-tint` | `rgba(56, 189, 248, 0.12)` | Fundo discreto de chips informativos e cabeçalho de leitura IA |
| **Positivo / Alta** | `--sem-up` | `#10B981` | Variação `> 0`, lucro (`7.72:1` vs canvas; sempre com `+` e ícone SVG direcional) |
| **Negativo / Baixa (gráfico)** | `--sem-down` | `#F43F5E` | Variação `< 0`, candles de baixa, bordas de erro (`5.33:1` vs canvas, `4.56:1` vs elevado) |
| **Negativo / Baixa (texto)** | `--sem-down-text` | `#FB7185` | Texto de perda em tabelas densas (`7.27:1` vs canvas, `6.22:1` vs elevado; sempre com `−` e ícone SVG) |
| **Atenção / Stale / Favorito** | `--sem-warn` | `#F59E0B` | Dado em cache (`stale: true`), estrela de Favoritos, fonte degradada, volume `>= 2×` (`9.11:1` vs canvas) |

### 3.2 Light Mode (Nativo — *Porcelain & Emerald*, `[data-theme="light"]`)

| Papel Semântico | Token CSS | Valor | Contraste / Uso |
|---|---|---|---|
| **Canvas principal** | `--bg-canvas` | `#F8FAFC` | Fundo global em porcelana fria de alta limpeza |
| **Superfície / Painéis** | `--bg-surface` | `#F1F5F9` | Header, barra de filtros, painéis secundários |
| **Superfície elevada** | `--bg-elevated` | `#FFFFFF` | Tabelas principais, cards primários, modais, drawers, inputs |
| **Hairline (`1px`)** | `--line` | `rgba(15, 23, 42, 0.09)` | Divisores de tabela e contornos de containers |
| **Borda forte (input/ativo)** | `--line-strong` | `rgba(15, 23, 42, 0.18)` | Campos ativos e botão secundário |
| **Bisel superior sutil** | `--edge-highlight` | `inset 0 1px 0 rgba(255, 255, 255, 0.90)` | Brilho de borda superior em superfícies elevadas |
| **Tinta primária (`17.06:1`)** | `--ink` | `#0F172A` | Títulos, corpo e números financeiros (`17.85:1` sobre `#FFFFFF` — AAA) |
| **Tinta secundária (`7.24:1`)** | `--muted` | `#475569` | Rótulos `13px`, timestamps, metadados (`>= 6.92:1` em superfície) |
| **Accent de marca (gráfico)** | `--action` | `#059669` | Emerald de marca exclusivamente para bordas ativas, indicador de borda inferior de aba, anel de foco e elementos gráficos (`>= 3.44:1` AA não-textual; nunca usar como fundo de CTA ou texto) |
| **Accent primário (CTA/texto)** | `--action-strong` | `#047857` | Preenchimento obrigatório de CTA primário e todo texto/aba ativa/link Emerald (`5.48:1` com `#FFFFFF`, `>= 5.01:1` sobre superfícies neutras e `>= 4.58:1` sobre `--action-tint`) |
| **Hover do accent** | `--action-hover` | `#065F46` | Hover de botão primário e links (`7.68:1` sobre `#FFFFFF`) |
| **Tinta translúcida Emerald** | `--action-tint` | `rgba(5, 150, 105, 0.08)` | Preenchimento sutil de aba ativa e chips selecionados (garante `>= 4.58:1` para texto `--action-strong` `#047857`) |
| **Texto sobre `--action-strong`** | `--action-ink` | `#FFFFFF` | Contraste `5.48:1` sobre `#047857` (proibido usar sobre `#059669`) |
| **Accent analítico (gráfico)** | `--accent-info` | `#0284C7` | Ciano analítico para bordas, ícones e marcas (`>= 3.74:1` AA não-textual) |
| **Accent analítico (texto)** | `--accent-info-text` | `#0369A1` | Texto de selos informativos e `Leitura IA` (`>= 5.42:1` AA em todas as superfícies) |
| **Tinta translúcida Ciano** | `--accent-info-tint` | `rgba(2, 132, 199, 0.10)` | Fundo sutil de blocos informativos |
| **Positivo / Alta** | `--sem-up` | `#047857` | Variação `> 0` (`>= 5.01:1` AA; sempre com `+` e ícone SVG direcional) |
| **Negativo / Baixa (gráfico)** | `--sem-down` | `#E11D48` | Candles de baixa, bordas de erro (`>= 4.29:1`) |
| **Negativo / Baixa (texto)** | `--sem-down-text` | `#BE123C` | Texto de queda/prejuízo (`>= 5.74:1` AA; sempre com `−` e ícone SVG direcional) |
| **Atenção / Stale / Favorito** | `--sem-warn` | `#B45309` | Dado em cache, fonte degradada, volume `>= 2×` (`>= 4.58:1` AA) |

### 3.3 Geometria & Raios (`data-radius="precision"`)
Raios refinados de terminal FinTech moderno — sem arestas rígidas antiquadas e sem bolhas excessivas:
- **Controles, botões, inputs, abas e badges (`--radius-control`)**: `6px`
- **Cards, painéis de métricas, containers de tabela e gráficos (`--radius-panel`)**: `10px`
- **Modais, drawers, popovers e menus flutuantes (`--radius-overlay`)**: `12px`
- **Pílulas de status pontuais (`--radius-pill`)**: `9999px` (reservado apenas para `StatusMark`, pontos de sessão de mercado e trilho de `toggle`)

### 3.4 Tokens CSS (`@theme`), Escala de Movimento & Superfícies Nativas (`frontend/src/index.css` — Tailwind CSS `4.3.5`)

```css
@import "tailwindcss";

@theme inline {
  --font-sans: "Plus Jakarta Sans Variable", "Plus Jakarta Sans", ui-sans-serif, system-ui, -apple-system, sans-serif;
  --font-mono: "JetBrains Mono Variable", "JetBrains Mono", ui-monospace, SFMono-Regular, monospace;

  --color-canvas: var(--bg-canvas);
  --color-surface: var(--bg-surface);
  --color-elevated: var(--bg-elevated);
  --color-line: var(--line);
  --color-line-strong: var(--line-strong);
  --color-ink: var(--ink);
  --color-muted: var(--muted);
  --color-action: var(--action);
  --color-action-strong: var(--action-strong);
  --color-action-hover: var(--action-hover);
  --color-action-tint: var(--action-tint);
  --color-action-ink: var(--action-ink);
  --color-info: var(--accent-info);
  --color-info-text: var(--accent-info-text);
  --color-info-tint: var(--accent-info-tint);
  --color-up: var(--sem-up);
  --color-down: var(--sem-down);
  --color-down-text: var(--sem-down-text);
  --color-warn: var(--sem-warn);

  /* Precision FinTech radius scale */
  --radius-control: 6px;
  --radius-panel: 10px;
  --radius-overlay: 12px;
  --radius-pill: 9999px;
}

:root {
  color-scheme: dark;
  /* Palette: Obsidian Precision & Krypton Emerald */
  --bg-canvas: #090c12;
  --bg-surface: #10151f;
  --bg-elevated: #161e2b;
  --line: rgba(255, 255, 255, 0.08);
  --line-strong: rgba(255, 255, 255, 0.16);
  --edge-highlight: inset 0 1px 0 rgba(255, 255, 255, 0.05);
  --ink: #f1f5f9;
  --muted: #94a3b8;
  --action: #10b981;
  --action-strong: #10b981;
  --action-hover: #34d399;
  --action-tint: rgba(16, 185, 129, 0.14);
  --action-ink: #04120c;
  --accent-info: #38bdf8;
  --accent-info-text: #38bdf8;
  --accent-info-tint: rgba(56, 189, 248, 0.12);
  --sem-up: #10b981;
  --sem-down: #f43f5e;
  --sem-down-text: #fb7185;
  --sem-warn: #f59e0b;

  /* transitions.dev (_root.css) verified motion scale */
  --duration-stagger: 40ms;
  --duration-micro: 80ms;
  --duration-quick: 150ms;
  --duration-fast: 250ms;
  --duration-medium: 350ms;
  --duration-slow: 400ms;
  --duration-very-slow: 500ms;

  --ease-smooth-out: cubic-bezier(0.22, 1, 0.36, 1);
  --ease-in-out: ease-in-out;
  --ease-out: ease-out;
  --ease-linear: linear;
  --ease-bounce: cubic-bezier(0.34, 1.36, 0.64, 1);

  --scale-large: 0.96;
  --scale-medium: 0.97;
  --scale-small: 0.98;
  --distance-micro: 4px;
  --distance-small: 6px;
  --distance-base: 8px;
  --distance-medium: 12px;
}

[data-theme="light"] {
  color-scheme: light;
  /* Palette: Porcelain & Emerald */
  --bg-canvas: #f8fafc;
  --bg-surface: #f1f5f9;
  --bg-elevated: #ffffff;
  --line: rgba(15, 23, 42, 0.09);
  --line-strong: rgba(15, 23, 42, 0.18);
  --edge-highlight: inset 0 1px 0 rgba(255, 255, 255, 0.9);
  --ink: #0f172a;
  --muted: #475569;
  --action: #059669;
  --action-strong: #047857;
  --action-hover: #065f46;
  --action-tint: rgba(5, 150, 105, 0.08);
  --action-ink: #ffffff;
  --accent-info: #0284c7;
  --accent-info-text: #0369a1;
  --accent-info-tint: rgba(2, 132, 199, 0.1);
  --sem-up: #047857;
  --sem-down: #e11d48;
  --sem-down-text: #be123c;
  --sem-warn: #b45309;
}

/* Superfícies nativas do navegador (impeccable craft-floor) */
::selection {
  background: var(--action-strong);
  color: var(--action-ink);
}
input, textarea {
  caret-color: var(--action);
}
a {
  text-underline-offset: 0.2em;
}
:focus-visible {
  outline: 2px solid var(--action);
  outline-offset: 2px;
}

/* Garantia global de redução de movimento (WCAG 2.1 / transitions.dev) */
@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after {
    animation-duration: 0.01ms !important;
    animation-iteration-count: 1 !important;
    transition-duration: 0.01ms !important;
    scroll-behavior: auto !important;
  }
}
```

> **CSP & Fontes Self-Hosted (`G4`)**: `Plus Jakarta Sans` e `JetBrains Mono` **DEVEM** ser empacotadas localmente via `@fontsource-variable/plus-jakarta-sans` (`5.3.0`) e `@fontsource-variable/jetbrains-mono` (`5.3.0`) — ou pacotes estáticos `@fontsource/plus-jakarta-sans@5.3.0` (`400.css`, `500.css`, `600.css`, `700.css`) e `@fontsource/jetbrains-mono@5.3.0` (`400.css`, `500.css`, `600.css`) — servidas exclusivamente de `'self'`. A política CSP aplica `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' blob:; connect-src 'self'; object-src 'none'; frame-ancestors 'none'` (zero Google Fonts CDN, zero scripts inline/`eval`, mantendo suporte a estilos inline de `motion`/gráficos e pré-visualização `blob:` no `Deep Chart`).

---

## 4. Tipografia (`Operate` vs `Persuade`) e Precisão Financeira

### 4.1 Escala Fixa em `rem` no Modo `Operate` (`impeccable/operate.md`)
Em telas de aplicativo/dashboard, utiliza-se **escala fixa em `rem`** com razão enxuta (`1.125–1.2`), evitando `clamp()` fluido que distorce hierarquia em painéis densos:

| Nível | Tamanho / Peso | Fonte | Uso |
|---|---|---|---|
| **Valor KPI Principal** | `1.5rem` (`24px`) / `600`, tracking `-0.02em` | `JetBrains Mono tabular-nums` | Patrimônio total, P&L consolidado, preço spot em detalhe |
| **Título de Página (`h1`)** | `1.375rem` (`22px`) / `600`, tracking `-0.025em` | `Plus Jakarta Sans` | Cabeçalho do módulo (`Portfólio`, `Indicadores`, `Stocks`) |
| **Título de Seção (`h2`)** | `1.125rem` (`18px`) / `600`, tracking `-0.015em` | `Plus Jakarta Sans` | Painéis, abas, títulos de gráfico e drawers |
| **Texto de Leitura (`body`)** | `1rem` (`16px`) / `400`, `lh 1.55`, `max-w-[65ch]` | `Plus Jakarta Sans` | Sínteses IA/determinísticas, notícias, avisos, textos longos |
| **Célula de Tabela / Controle** | `0.875rem` (`14px`) / `500` | `Plus Jakarta Sans` / `JetBrains Mono` | Tabelas densas (`44px` altura por linha clicável), botões, filtros |
| **Rótulo / Meta / Badge** | `0.8125rem` (`13px`) / `500` | `Plus Jakarta Sans` / `JetBrains Mono` | Cabeçalhos `<th>`, timestamps, status de sessão, selos |

- **Piso absoluto**: **nenhum texto abaixo de `13px`** em toda a aplicação (incluindo rodapé legal, badges, legendas e timestamps).
- **Sentence case em tudo**: nunca usar `uppercase` com `letter-spacing` artificial em cabeçalhos, abas ou rótulos.
- **Mono exclusivamente para dados**: `JetBrains Mono` é aplicado em 100% dos preços, percentuais, tickers, datas UTC/BRT, RSI/Supertrend/Pivot Points e códigos — nunca como decoração em parágrafos narrativos.

### 4.2 Formatação Financeira & Temporal (`G2`)
- **Alinhamento numérico**: 100% das colunas numéricas alinhadas à direita (`text-right font-mono tabular-nums lining-nums`).
- **Precisão exata (`BigDecimal` → `DecimalString`)**: formatação pura a partir das strings `DecimalString` recebidas do OpenAPI 3.1 (zero `double`/`float`/`Number` em cálculos financeiros, técnicos ou percentuais).
- **Escala adaptativa**: `>= 1.00` → `2` casas; `0.01–0.9999` → `4` casas; `< 0.01` → até `8` casas significativas.
- **Moeda global padrão `USD`**: `USD`, `BRL` e `EUR` gerenciados via `CurrencyContext` + `007 platform`, com **0% de redirecionamento acidental para `BRL`**.
- **Modo Privacidade (`001`)**: substitui saldos/quantidades por `••••••` com `min-width` reservado (*zero CLS*).
- **Fusos horários**: `TIMESTAMPTZ` (UTC) exibido em `America/Sao_Paulo` (`BRT`) com tooltip mostrando ISO UTC; pregões sinalizam explicitamente `NYSE/Nasdaq ET`, `B3 BRT` ou `Cripto 24/7 UTC`.

---

## 5. Sistema de Movimento & Componentes Interativos (`transitions.dev` + `reactbits.dev`)

A BitKryn adota uma arquitetura de movimento **em duas camadas complementares**, 100% compatível com a política CSP (`script-src 'self'; style-src 'self' 'unsafe-inline'`), `prefers-reduced-motion` e **zero dual-engine bloat** (apenas CSS puro + `motion@14.14.0`; componentes GSAP são proibidos).

### 5.1 Camada 1 — Micro-Transições CSS GPU-Accelerated ([`transitions.dev`](https://transitions.dev/), Free Tier)
- **Propósito**: espinha dorsal tátil do modo **`Operate`** (`001`–`007`). Zero dependências JS de runtime, seletores `.t-*` limpos, `@media (prefers-reduced-motion: reduce)` embutido em 100% das receitas e 0 chamadas CDN.
- **Diretório canônico**: `frontend/src/shared/motion/`
- **Comandos CLI verificados (`transitions-dev@0.3.0`)**:
  ```bash
  # Listar receitas disponíveis
  npx transitions-dev list

  # Instalar SOMENTE os 20 slugs curados e aprovados no diretório canônico (PROIBIDO usar --free, que puxa slugs banidos como card-tilt/like-button/avatar-group-hover)
  npx transitions-dev add tabs-sliding menu-dropdown modal panel-reveal card-resize accordion number-pop-in spinning-counter icon-swap success-check error-state-shake skeleton-reveal tooltip toast banner-stacking toggle checkbox-check input-clear-dissolve thinking-states streaming-text --dir frontend/src/shared/motion
  ```
- **Catálogo Curado de Slugs `transitions.dev` (100% Free Tier Verificado) → Módulos BitKryn**:

| Slug `transitions.dev` | Classes `.t-*` | Aplicação Exata na BitKryn | Regras de Engenharia & A11y |
|---|---|---|---|
| `tabs-sliding` | `.t-tabs`, `.t-tab`, `.t-tabs-pill` | **13 sub-abas unificadas de `Indicadores`** (`Monitor` + 12 abas do Radar) e seletores de janela (`1h`/`24h`/`7d`/`30d` no `Bubble`; `1D`/`1W`/`1M`/`1Y`) | Inicializar posição da pílula ativa com `transition: none` + reflow forçado no mount para evitar flash deslizando de `x = 0`. |
| `menu-dropdown` | `.t-dropdown` | Dropdown `Monitor ▾`, seletor `Selecione uma crypto`, seletor de moeda (`USD`/`BRL`/`EUR`), popover de `Filtro` e menus de coluna | Sempre renderizado via React Portal / Popover API (`position: fixed`) para nunca sofrer corte em containers `overflow-x-auto`. |
| `modal` | `.t-modal` | Modais de confirmação destrutiva (`001`), formulário focado `Registrar aporte`/`Registrar retirada` e gráfico inline `/inline-chart` (`002`) | Fechamento garantido via `ESC`, foco preso (*focus trap*) e retorno de foco ao gatilho. |
| `panel-reveal` | `.t-panel-slide` | Drawers laterais: lotes/Custo Médio (`001`), painel de filtros avançados (`002`/`003`), histórico e parâmetros do Deep Chart (`007`), detalhe de notícia (`007`) | Deslizamento GPU-only (`transform`/`opacity`) em `250ms` (`--duration-fast`). |
| `card-resize` & `accordion` | `.t-resize` | Linhas expansíveis de tabela, detalhamento de lotes por ativo (`001`), divulgação progressiva de fórmulas de indicadores (`002`/`006`) | Evita aninhamento > 2 níveis e substitui modais desnecessários. |
| `number-pop-in` & `spinning-counter` | `.t-digit-slot`, `.t-digit-group`, `.t-digit` / `.t-reel`, `.t-reel-col`, `.t-reel-digit` | Atualizações de preço/KPI e contadores ao vivo (`001`, `002`, `004`) | Obrigatório `font-mono tabular-nums lining-nums`, sempre alimentado por string formatada a partir de `DecimalString` (zero float math). |
| `icon-swap` | `.t-icon-swap`, `.t-icon` | Toggle Dark/Light (`Sun`/`Moon`), toggle Privacidade (`Eye`/`EyeOff`), Favoritos (`Star`), `Tela cheia` (`Maximize2`/`Minimize2`), chevron de ordenação | Mantém ícone exclusivamente `lucide-react` (`1.5px`). |
| `success-check` | `.t-success-check` | Confirmação pós-envio de `Registrar aporte`, `Registrar retirada`, criação de filtro customizado (`003`) e preferências salvas (`007`) | Feedback discreto em `--action` (`#10B981`). |
| `error-state-shake` | `.t-input-wrap`, `.t-input`, `.t-error-msg` | Erro de validação RFC 9457 (`ProblemDetail.violations[]`) nos formulários de `001` e `003` | Manter classe `.is-error` ortogonal a `.is-shaking` para permitir replay do shake em re-submissões inválidas. |
| `skeleton-reveal` | `.t-skel`, `.t-skel-skeleton`, `.t-skel-content` | Carregamento inicial de tabelas (`Portfólio`, `Radar`, `Stocks`), `KpiStatRow` e gráficos (`TradingViewChart`, `BubbleCanvas`) | Altura fixa travada (`CLS < 0.05`); proibido spinner solto centralizado. |
| `tooltip`, `toast`, `banner-stacking` | `.t-tt-group`, `.t-tt`, `.t-tt-trigger` / `.t-toast` | Tooltips de indicadores/ISO UTC, toasts de mutação, empilhamento de `StaleDataBadge` / `SourceDegradationBanner` / `QuotaRetryBanner` | Tooltips acessíveis por teclado (`focus-visible`) e `aria-describedby`. |
| `toggle`, `checkbox-check`, `input-clear-dissolve` | `.t-toggle`, `.t-toggle-thumb` | Toggles de densidade/preferências, checkboxes de filtros compostos (`E`/AND), limpeza rápida de busca (`002`, `004`) | Alvo de toque `>= 44×44px` no mobile. |
| `thinking-states` & `streaming-text` | `.t-think`, `.t-think-text` / `.t-stream`, `.t-stream-w` | Estado de processamento e revelação textual de `Leitura IA` / `Resumo determinístico` (`004`, `006`, `007`) | Estilizado em **Krypton Ice Cyan (`#38BDF8` / `#0369A1`)**, superfície neutra, zero violeta, sempre acompanhado de `NonAdvisoryNotice`. |

- **Slugs `transitions.dev` explicitamente banidos (Anti-Slop)**: `card-tilt` (tilt 3D), `like-button`, `avatar-group-hover` e todas as receitas pagas/gamificadas (`confetti-burst`, `gooey-plus-menu`, `pro-gradient-text`).

### 5.2 Camada 2 — Componentes Interativos Copy-Owned ([`reactbits.dev`](https://reactbits.dev/), `TS-TW`)
- **Propósito**: acabamento tátil cirúrgico em cartões-chave, indicadores de frescor ao vivo, números de destaque e cenários arquiteturais da Landing / estados vazios — **possuídos no repositório** (sem pacote opaco de terceiros).
- **Diretório canônico**: `frontend/src/shared/components/reactbits/`
- **Configuração do Registry (`frontend/components.json`)**:
  ```json
  {
    "$schema": "https://ui.shadcn.com/schema.json",
    "style": "new-york",
    "rsc": false,
    "tsx": true,
    "tailwind": {
      "config": "",
      "css": "src/index.css",
      "baseColor": "slate",
      "cssVariables": true
    },
    "aliases": {
      "components": "@/shared/components",
      "utils": "@/shared/utils/cn",
      "ui": "@/shared/components/ui",
      "lib": "@/shared/lib",
      "hooks": "@/shared/hooks"
    },
    "registries": {
      "@react-bits": "https://reactbits.dev/r/{name}.json"
    }
  }
  ```
- **Comandos CLI verificados (`TS-TW`)**:
  ```bash
  # Primário via shadcn CLI
  npx shadcn@latest add @react-bits/<Name>-TS-TW

  # Alternativo via jsrepo CLI
  npx jsrepo@latest add https://reactbits.dev/r/<Name>-TS-TW
  ```
- **Regra de Runtime Único**: utilizar **exclusivamente** componentes `motion` (`motion@14.14.0`, import `motion/react`) ou **zero-dep**. Componentes baseados em GSAP (`SplitText`, `FadeContent`, `AnimatedContent`) e dependências extras não aprovadas (`gsap`, `three` — verificar no download de `DotGrid-TS-TW` e `Beams-TS-TW`) são **banidos** para evitar bundle duplo.
- **Catálogo Curado `reactbits.dev` (`TS-TW` 100% Verificado) → Módulos BitKryn**:

| Componente `TS-TW` | Categoria | Deps | Reduced Motion Nativo | Onde Usar na BitKryn (e Limites Rígidos) |
|---|---|---|---|---|
| `CountUp-TS-TW` | TextAnimations | `motion` | Sim | KPIs principais do `Portfólio` (`Patrimônio total`, `P&L consolidado`) **apenas no mount inicial** (nunca em células de polling `15s`/`60s`; respeita `privacyMode`). |
| `Counter-TS-TW` | Components | Nenhuma | Sim | Odômetro numérico zero-dep para contadores de ativos monitorados, alertas ativos e filtros selecionados (`tabular-nums`). |
| `SpotlightCard-TS-TW` | Components | Nenhuma | Sim | Cards de destaque da Landing (`Persuade`) e 4 cartões macro do topo de `Indicadores` / cartões resumo de `Portfólio`, usando props/tokens adaptáveis `var(--action-tint)` (Dark/Light). **Nunca em linhas de tabela.** |
| `GlareHover-TS-TW` | Animations | Nenhuma | Sim | CTA primário da Landing (`Persuade`) e cartão de entrada do `Deep Chart` (`007`) — brilho direcional único e contido, sem neon. |
| `ClickSpark-TS-TW` | Animations | Nenhuma (Canvas 2D) | Sim | Micro-confirmação tátil usando `var(--action)` (`#10B981` dark / `#059669` light via `getComputedStyle`) no clique de confirmação primária (`Registrar aporte` / `Criar alerta`), desativado automaticamente sob `prefers-reduced-motion`. |
| `DecryptedText-TS-TW` | TextAnimations | `motion` | Sim | Assinatura da marca (`BitKryn · Kr 36`) na Landing ou rótulo inline de selo `Leitura IA` no mount/hover. **Nunca em números financeiros ao vivo e nunca como eyebrow sobre títulos.** |
| `BlurText-TS-TW` | TextAnimations | `motion` | **Não — OBRIGATÓRIO encapsular com `useReducedMotion()` de `motion/react`** | Exclusivamente na entrada do `h1` do Hero da Landing (`Persuade`). Nunca em telas `Operate`. |
| `StatusMark-TS-TW` | Micro | `motion` | Sim | Indicador ao vivo de frescor de feed e sessão de mercado (`FRESH` em `--sem-up`, `STALE` em `--sem-warn`, `EXPIRED` em `--sem-down`). |
| `AnimatedList-TS-TW` | Components | Adaptar ícones | Sim | Opcional no feed de `Social` / `Notícias` (`007`) ou resultados de busca rápida — **OBRIGATÓRIO remover `@hugeicons/react` e `@hugeicons/core-free-icons` e substituir por `lucide-react` após a cópia** para manter família única de ícones. |
| `DotGrid-TS-TW` | Backgrounds | Nenhuma (Canvas/WebGL autocontido) | Sim | **ESTRITAMENTE Hero da Landing (`Persuade`) e estado vazio do `Deep Chart` (`007`)** usando `var(--bg-canvas)` + pontos via `var(--action)`/`var(--line-strong)` (`React.lazy`, pausado via `IntersectionObserver` fora da viewport). **Proibido atrás de tabelas, gráficos ou formulários.** |
| `Beams-TS-TW` | Backgrounds | Nenhuma (WebGL autocontido) | Sim | Backdrop arquitetural alternativo exclusivo do Hero da Landing (`Persuade`), feixe sutil via `var(--action)` / `var(--accent-info)`, zero violeta e sem dependência `three`/`gsap`. **Proibido em telas `Operate`.** |

- **Componentes `reactbits.dev` explicitamente banidos (Anti-Slop)**:
  - Shaders roxos/neon/gaming: `Aurora`, `Iridescence`, `PrismaticBurst`, `LiquidChrome`, `Hyperspeed`, `Galaxy`, `Balatro`, `Ballpit`, `EvilEye`, `Plasma`.
  - Glassmorphism, 3D e carrosséis: `FluidGlass`, `GlassSurface`, `GlassIcons`, `TiltedCard`, `BounceCards`, `Lanyard`, `Carousel`, `CircularCarousel`, `InfiniteCarousel`.
  - Sequestro de cursor e texto ruidoso: `BlobCursor`, `SplashCursor`, `GhostCursor`, `ImageTrail`, `GlitchText`, `FuzzyText`, `GradientText`.
  - Componentes GSAP (dual-engine banido): `SplitText`, `FadeContent`, `AnimatedContent`.

---

## 6. Layout, Navegação, Estados e Interações

### 6.1 Ritmo, Densidade e Overlays
- **Escala de espaçamento**: `4, 8, 12, 16, 24, 32, 48, 64, 96, 128` px (`Operate` usa densidade `8–32px`; `Persuade` usa `24–96px`).
- **Margens simétricas**: `.wrap` com `max-w-[1440px]` no app (`max-w-[1280px]` em páginas institucionais), gutter simétrico `16px–24px` mobile / `32px–48px` desktop.
- **Overlays nunca são cortados (`impeccable/operate.md`)**: dropdowns (`Monitor ▾`, `Selecione uma crypto`, `USD`), popovers de `Filtro` e tooltips usam `<dialog>`, Popover API ou React Portal (`position: fixed`) com receita `menu-dropdown` / `tooltip` para escapar de ancestrais com `overflow-x-auto`.
- **Coleções de chips/filtros (`ui-ux-pro-max`)**: usar `flex-wrap` ou botão operável `+N` para overflow — nunca esconder filtros ativos com `overflow: hidden`.

### 6.2 Barra de Navegação Fixa (`header.nav`)
- Altura `56px` (app) / `72px` (landing), fundo **100% opaco** (`var(--bg-surface)` — proibido `backdrop-blur`), linha inferior `1px solid var(--line)` desde o primeiro frame (`z-index: 10`).
- Primeiro filho focável: `<a class="skip-link" href="#top">Ir para o conteúdo</a>` (visível no primeiro `Tab` sem deslocar o wordmark `BitKryn`).
- **Itens principais** (`14px`–`15px` / `500`, `aria-current="page"` com borda inferior `2px` em `--action`, texto `--action-strong` e preenchimento `--action-tint`):
  `Portfólio` · `Indicadores` · `Monitor ▾` (`Alertas`, `Notícias`, `Money Flow [Em breve]`, `Topo Hunter [Em breve]`) · `Stocks` · `Bubble` · `Técnica` · `Social` · `Deep Chart`
- **Controles à direita**: Seletor de moeda (`USD`, padrão global sem redirect para `BRL`), toggle Dark/Light (`Sun`/`Moon` com `icon-swap` e `aria-label`), botão de Privacidade (`Eye`/`EyeOff` com `icon-swap` em `/portfolio`). Rota `/` abre direto em `/portfolio` (sem barreira de login na Fase 1; slot de conta reservado para Fase 2).
- **Mobile (`< 640px`)**: alvos de toque `>= 44×44px` com espaçamento `>= 8px`; botão de menu (`aria-expanded`) abre drawer/folha (`panel-reveal`) em tela cheia com linhas de `56px`; zero rolagem horizontal global (tabelas usam `overflow-x-auto` com 1ª coluna fixa).

### 6.3 Matriz Obrigatória de 7 Estados & Botões (`Operate`)
Todo componente interativo **DEVE** implementar os 7 estados completos (`impeccable/operate.md`):
1. **`default`** · 2. **`hover`** (elevação óptica sutil por superfície + borda `--line-strong` ou `--action-hover`) · 3. **`focus`** (`:focus-visible` `2px solid var(--action)` instantâneo, nunca encoberto pela navbar fixa) · 4. **`active`** (resposta tátil imediata em `80ms`) · 5. **`disabled`** (opacidade reduzida, cursor `not-allowed`, contraste legível) · 6. **`loading`** (**skeletons `skeleton-reveal` com altura fixa — `CLS < 0.05` — nunca spinner solto**) · 7. **`error` / `empty`** (erros por campo via RFC 9457 `violations[]` com `error-state-shake`; estados vazios que orientam a próxima ação concreta).

- **Botões (apenas 2 variantes principais, altura `40px` desktop / `44px` mobile, `radius: 6px`)**:
  - `.btn--primary`: preenchido com `--action-strong`, texto `--action-ink`, hover `--action-hover` (no máximo 1 CTA primário por visão).
  - `.btn--secondary`: fundo transparente ou `--bg-elevated`, borda `1px solid var(--line-strong)`, texto `--ink`, hover `--line-strong` + `--bg-elevated`.
- **Teclado**: tecla `ESC` fecha drawers, modais, popovers e modo `Tela cheia`; atualizações ao vivo nunca roubam foco do teclado.

---

## 7. Biblioteca de Componentes Compartilhados & Acessibilidade de Gráficos

Localização canônica: `frontend/src/shared/components/` (componentes de negócio), `frontend/src/shared/motion/` (`transitions.dev`) e `frontend/src/shared/components/reactbits/` (`reactbits.dev`).

| Componente | Regras de Design, Movimento, UX (`ui-ux-pro-max`) e React `19` |
|---|---|
| `KpiStatRow` | Faixa única elevada (`--bg-surface`, `--edge-highlight`, `radius: 10px`) com divisores `1px` (`--line`), números em `JetBrains Mono tabular-nums`, `CountUp-TS-TW` apenas no mount inicial (`Portfólio`), delta com `+`/`−` + ícone SVG direcional (`--sem-up`/`--sem-down-text`), `privacyMode` e `skeleton-reveal` de altura fixa. |
| `DataTable<T>` | Genérico fortemente tipado (`TanStack Table 8.21.3`), `key={row.id}` (nunca índice de array), ordenação `sort=<field>,asc\|desc` com `icon-swap`, `page`/`size`, wrapper `overflow-x-auto` com 1ª coluna fixa no mobile, linhas `44px`, hover `--bg-elevated` e cabeçalhos `<th>` acessíveis. |
| `TradingViewChart` | `Lightweight Charts 5.3.0` (`addSeries`), canvas em `--bg-surface`, grade discreta em `--line`, candles `--sem-up` (`#10B981`) / `--sem-down` (`#F43F5E`), máx. `500` candles visíveis por janela, barras de volume a `40%` de opacidade abaixo, distinção preenchido/vazado + leitura textual OHLC acessível (tabela/resumo sr-only ou alternável), controles por teclado (`+`/`-` zoom, `Reset`), atualizações ao vivo sem roubar foco, `Tela cheia` com `ESC`. |
| `BubbleCanvas` | `D3-force 3.0` dentro de `role="region"` com `aria-label`, resumo textual dos filtros ativos, legenda numérica da escala divergente (`--sem-down` → neutro → `--sem-up`), ticker + `%` em `JetBrains Mono` impressos dentro das bolhas e alternância 1-clique para **tabela acessível ordenável** com os mesmos filtros (`ui-ux-pro-max` a11y fallback). |
| `StaleDataBadge` | `13px` em `JetBrains Mono` integrado a `StatusMark-TS-TW`: leitura fresca (`--sem-up`: `Atualizado há 2 min`), em cache (`--sem-warn`: `Em cache · 14:20 BRT`) quando `stale: true`, ou expirada (`--sem-down`). |
| `MarketSessionBadge` | `StatusMark-TS-TW` + rótulo textual explícito (`Cripto 24/7 UTC`, `NYSE aberta · ET`, `NYSE fechada · Feriado`, `B3 aberta · BRT`, `B3 fechada · BRT`). |
| `NonAdvisoryNotice` | Variantes `footer`, `banner` (Deep Chart, Leitura IA, Fundos 13F) e `inline` (Score de Aceleração, Análise Técnica), em superfície neutra `--bg-surface` + borda `1px solid var(--line)` + ícone `Info` em `--accent-info`. |
| `SourceDegradationBanner` | Faixa isolada ao bloco afetado (com `banner-stacking`) quando uma fonte gratuita está degradada (X/Twitter no Social ou failover Yahoo → Finnhub/EDGAR em Stocks), em `--sem-warn`. |
| `QuotaRetryBanner` | Resposta `429`/`503` com `Retry-After` (Deep Chart / Leitura IA): preserva pré-visualização/contexto e exibe botão secundário `Tentar novamente`. |
| `ProblemDetailAlert` | Mapeia RFC 9457 (`title`, `detail`, `code`, `violations[{field, message}]`) integrado a `error-state-shake`, associando erros por campo (`aria-invalid="true"`, `aria-describedby`, foco automático no 1º campo inválido após submit). |
| `SafeExternalLink` | Valida protocolo `https://`, `target="_blank" rel="noopener noreferrer"`, ícone `ExternalLink` (`aria-hidden="true"`), zero `dangerouslySetInnerHTML`. |

---

## 8. Blueprint Visual por Módulo (`001`–`007`)

- **`001` Portfólio (`/portfolio`)**: Seletor de carteira + CTA primário `Registrar aporte` (com `ClickSpark-TS-TW` + `success-check`) e secundário `Registrar retirada` (ambos com `Idempotency-Key` UUID por submissão e validação `ProblemDetailAlert`), `KpiStatRow` (4 métricas com `CountUp-TS-TW` no mount e `privacyMode`), tabela consolidada Cripto + Stocks (`60s`), gráfico de alocação e drawer lateral (`panel-reveal`) de lotes/anotações explicando **Custo Médio Proporcional**.
- **`002` + `003` Indicadores — Monitor & Radar Cripto (`/radar` e `/monitor`)**:
  - **Cabeçalho macro persistente (`15m`)**: 4 cartões compactos com `SpotlightCard-TS-TW` (`Sentimento Diário do Bitcoin`, `Dominância do Bitcoin %`, `Tendência do Dólar USD`, `Tendência do Ouro`) sempre visíveis ao alternar entre sub-abas.
  - **Toolbar de controles**: título `Indicadores` (`h1`) à esquerda; à direita, seletor `Selecione uma crypto` (`menu-dropdown` via Portal), toggle de Favoritos (`Star` em `--sem-warn` com `icon-swap`), botão `Filtro` em destaque (`--action-strong` + `--action-ink`) quando ativo (motor componível `E`/AND com chips em `flex-wrap`, `Aplicar` e `Limpar`) e botão `Tela cheia` (`Maximize2`/`ESC`).
  - **Barra horizontal rolável com `tabs-sliding` contendo as 13 sub-abas unificadas em 1 clique** (aba ativa realçada em `--action-tint` + texto `--action-strong` + indicador inferior `--action`):
    1. `Monitor` (`003`: Feed cronológico `Real Time` 5m + presets + filtros customizados `AND` com validação RFC 9457)
    2. `BTC vs Altcoins`
    3. `Performance`
    4. `Tendência`
    5. `RSI`
    6. `Stoch`
    7. `Supertrend`
    8. `Volume de Atenção`
    9. `MACD Signal`
    10. `Bollinger`
    11. `SMA`
    12. `EMA`
    13. `Suportes e Resistências` (`Pivot Points S1–S3 / R1–R3`)
    — todas as abas do Radar (`002`) sobre o Top 250 Cripto com `Rank`, paginação, `Counter-TS-TW` de ativos filtrados e modal (`modal`) de gráfico inline `TradingViewChart` (`/inline-chart`) preservando filtros e página ativa.
- **`004` Stocks Inteligência (`/stocks` e `/stocks/:ticker`)**: Busca instantânea sob demanda (`input-clear-dissolve`) de qualquer ticker EUA, tabela Top 200 e página de detalhe com `MarketSessionBadge`, `StaleDataBadge`, medidor neutro `0–100` (`Score de aceleração` + `NonAdvisoryNotice`), abas (`tabs-sliding`: `Visão geral`, `Fundamentalistas`, `Insiders`, `ETFs`, `Dividendos`, `Short interest`, `Fundos 13F` com selo de defasagem trimestral, `Notícias corporativas`) e painel de resumo com etiqueta em **Krypton Ice Cyan** (`Leitura IA` / `Resumo determinístico` + `thinking-states` / `streaming-text`, zero violeta).
- **`005` Bubble Heatmap (`/bubble`)**: Toolbar com mercado (`Cripto Top 250` | `EUA Top 200` | `B3 Top 100`), janela (`tabs-sliding`: `1h`/`24h`/`7d`/`30d`), `MarketSessionBadge`, alternância 1-clique `Bolhas / Tabela` e `Tela cheia` (`ESC`), com cancelamento de requisições concorrentes via `AbortController`.
- **`006` Análise Técnica Auto (`/technical-analysis`)**: Cabeçalho do lote atômico (`07:00 BRT`), filtros de mercado/indicador, `TradingViewChart` com `S1–S3`/`R1–R3` e Preço de Virada Supertrend, tabela determinística e painel sob demanda `Gerar leitura comentada` (superfície neutra `--bg-surface`, borda `1px`, selo `--accent-info`, `thinking-states`/`streaming-text` e `NonAdvisoryNotice`).
- **`007` Social, Notícias & Deep Chart (`/social`, `/news`, `/deep-chart`)**:
  - `Social`: ranking `30m` + `SourceDegradationBanner` isolado quando X/Twitter estiver degradado.
  - `Notícias`: feed unificado macro & cripto (sem duplicar `004`), com `AnimatedList-TS-TW` opcional (ícones convertidos para `lucide-react`) e chips clicáveis de ativos preservando moeda global `USD`.
  - `Deep Chart`: dropzone seguro (`PNG, JPEG ou WebP até 10 MB — SVG bloqueado`) com backdrop arquitetural sutil `DotGrid-TS-TW` apenas no estado vazio (lazy-loaded e respeitando `prefers-reduced-motion`), pré-visualização preservada em erro `503`/`429` (`QuotaRetryBanner`), leitura estruturada em superfície neutra + selo Ice Cyan (`Leitura IA`) + `NonAdvisoryNotice` obrigatório e histórico lateral (`panel-reveal`) por `owner_id`.

---

## 9. Performance React `19`, Segurança de UI e Gates de Entrega

- **Boas práticas React `19.3.1` (`ui-ux-pro-max`)**:
  - *Code-splitting* por módulo via `React.lazy` (carregando `Lightweight Charts`, `D3-force` e backgrounds WebGL `DotGrid-TS-TW`/`Beams-TS-TW` sob demanda).
  - Preferir otimização do React Compiler / medição real em vez de `useMemo`/`useCallback`/`React.memo` indiscriminados; usar `key={item.id}` estável em todas as listas dinâmicas.
  - Cancelar requisições obsoletas via `TanStack Query` + `AbortSignal` ao trocar filtros rapidamente.
  - Garantir bundle único de movimento (`CSS transitions.dev` + `motion@14.14.0`; zero GSAP).
- **Segurança Frontend (`G4` / `G6`)**: zero `dangerouslySetInnerHTML`, zero `innerHTML`, zero URLs `javascript:`, zero segredos em `VITE_*`, zero fontes ou scripts remotos (CSP `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' blob:; connect-src 'self'`), validação visual espelhando `@Valid` do backend.
- **Gates Obrigatórios antes de Concluir qualquer Entrega Visual**:
  1. **Constituição & React/TS (`G6`/`G7`)**: `tsc --noEmit` (zero erros em `strict: true`) + `vitest run` + auditoria estática (zero violeta `OKLCH 270°–330°`, zero `dangerouslySetInnerHTML`, zero emoji como ícone, zero GSAP/Hugeicons vazados).
  2. **Auditoria de App (`Operate`)**: revisão de contraste WCAG 2.1 AA, 7 estados completos, `prefers-reduced-motion` (incluindo `useReducedMotion()` no `BlurText-TS-TW`), acessibilidade de gráficos/tabelas e passagem de polimento com `impeccable` (`audit` / `polish` / `harden`).
  3. **Finish Gate de Site/Landing (`Persuade`)**: `copy-lint.mjs`, `consistency.mjs`, `assets/layout/check.mjs`, `perf.mjs` e `gate.mjs` (`.agents/skills/taste-skill/scripts/`) até `GATE: PASS`.
