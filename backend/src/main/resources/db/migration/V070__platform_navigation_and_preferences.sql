-- V070: Platform Navigation Catalog and Global Preferences (owner_id + FORCE RLS)

CREATE TABLE pl_navigation_module (
    module_key          VARCHAR(40)  PRIMARY KEY,
    parent_key          VARCHAR(40)  NULL REFERENCES pl_navigation_module(module_key),
    label_pt_br         VARCHAR(60)  NOT NULL,
    route_path          VARCHAR(120) NOT NULL,
    display_order       SMALLINT     NOT NULL,
    is_default_landing  BOOLEAN      NOT NULL DEFAULT FALSE,
    availability_status VARCHAR(24)  NOT NULL CHECK (availability_status IN ('AVAILABLE', 'FUTURE_EXTENSION')),
    future_notice_pt_br VARCHAR(300) NULL
);

CREATE UNIQUE INDEX uq_pl_navigation_default_landing
    ON pl_navigation_module (is_default_landing)
    WHERE is_default_landing = TRUE;

INSERT INTO pl_navigation_module (
    module_key, parent_key, label_pt_br, route_path, display_order,
    is_default_landing, availability_status, future_notice_pt_br
)
VALUES
    ('PORTFOLIO',          NULL,      'Portfólio',        '/portfolio',          1,  TRUE,  'AVAILABLE',        NULL),
    ('RADAR',              NULL,      'Radar',            '/radar',              2,  FALSE, 'AVAILABLE',        NULL),
    ('STOCKS',             NULL,      'Stocks',           '/stocks',             3,  FALSE, 'AVAILABLE',        NULL),
    ('BUBBLE',             NULL,      'Bubble',           '/bubble',             4,  FALSE, 'AVAILABLE',        NULL),
    ('TECHNICAL_ANALYSIS', NULL,      'Análise Técnica',  '/technical-analysis', 5,  FALSE, 'AVAILABLE',        NULL),
    ('SOCIAL',             NULL,      'Social',           '/social',             6,  FALSE, 'AVAILABLE',        NULL),
    ('DEEP_CHART',         NULL,      'Deep Chart',       '/deep-chart',         7,  FALSE, 'AVAILABLE',        NULL),
    ('MONITOR',            NULL,      'Monitor',          '/monitor',            8,  FALSE, 'AVAILABLE',        NULL),
    ('MONITOR_ALERTS',     'MONITOR', 'Alertas',          '/monitor',            9,  FALSE, 'AVAILABLE',        NULL),
    ('NEWS',               'MONITOR', 'Notícias',         '/monitor/news',       10, FALSE, 'AVAILABLE',        NULL),
    ('MONEY_FLOW',         'MONITOR', 'Money Flow',       '/monitor/money-flow', 11, FALSE, 'FUTURE_EXTENSION',
        'O módulo Money Flow está planejado como extensão futura da plataforma BitKryn e ainda não está disponível nesta versão.'),
    ('TOPO_HUNTER',        'MONITOR', 'Topo Hunter',      '/monitor/topo-hunter',12, FALSE, 'FUTURE_EXTENSION',
        'O módulo Topo Hunter está planejado como extensão futura da plataforma BitKryn e ainda não está disponível nesta versão.')
ON CONFLICT (module_key) DO NOTHING;

CREATE TABLE pl_global_preference (
    owner_id           UUID        PRIMARY KEY DEFAULT '00000000-0000-0000-0000-000000000001',
    preferred_currency VARCHAR(3)  NOT NULL DEFAULT 'USD' CHECK (preferred_currency IN ('USD', 'BRL', 'EUR')),
    last_active_module VARCHAR(40) NOT NULL DEFAULT 'PORTFOLIO',
    display_timezone   VARCHAR(64) NOT NULL DEFAULT 'America/Sao_Paulo',
    version            INTEGER     NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE pl_global_preference ENABLE ROW LEVEL SECURITY;
ALTER TABLE pl_global_preference FORCE ROW LEVEL SECURITY;

CREATE POLICY owner_access ON pl_global_preference
    AS PERMISSIVE
    FOR ALL
    TO app_user
    USING (owner_id = sh_current_owner_id())
    WITH CHECK (owner_id = sh_current_owner_id());

CREATE POLICY owner_isolation ON pl_global_preference
    AS RESTRICTIVE
    FOR ALL
    TO app_user
    USING (owner_id = sh_current_owner_id())
    WITH CHECK (owner_id = sh_current_owner_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON pl_navigation_module, pl_global_preference TO app_user;
