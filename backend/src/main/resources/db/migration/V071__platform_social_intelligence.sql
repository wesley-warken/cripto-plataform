-- V071: Platform Social Intelligence (sources status, signals, public influencers)

CREATE TABLE pl_social_source_status (
    source_code         VARCHAR(32)  PRIMARY KEY,
    display_name        VARCHAR(80)  NOT NULL,
    source_tier         VARCHAR(24)  NOT NULL CHECK (source_tier IN ('FREE_PUBLIC', 'OPTIONAL_FREE_AUTH', 'RESTRICTED_OR_PAID')),
    availability_status VARCHAR(32)  NOT NULL CHECK (availability_status IN (
        'OPERATIONAL', 'DEGRADED', 'RATE_LIMITED', 'UNAVAILABLE_REGIONAL', 'UNAVAILABLE_PAID_ONLY', 'DISABLED'
    )),
    is_degraded         BOOLEAN      NOT NULL DEFAULT FALSE,
    user_notice_pt_br   VARCHAR(400) NULL,
    last_success_at     TIMESTAMPTZ  NULL,
    last_attempt_at     TIMESTAMPTZ  NULL,
    next_retry_at       TIMESTAMPTZ  NULL,
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

INSERT INTO pl_social_source_status (
    source_code, display_name, source_tier, availability_status, is_degraded, user_notice_pt_br, updated_at
)
VALUES
    ('BLUESKY_PUBLIC',     'Bluesky (Público)',   'FREE_PUBLIC',        'OPERATIONAL',          FALSE, NULL, NOW()),
    ('COINGECKO_TRENDING', 'CoinGecko Trending',  'FREE_PUBLIC',        'OPERATIONAL',          FALSE, NULL, NOW()),
    ('REDDIT_OAUTH',       'Reddit (OAuth2)',     'OPTIONAL_FREE_AUTH', 'DISABLED',             FALSE,
        'Integração opcional Reddit desativada por padrão (sem credenciais OAuth2 configuradas).', NOW()),
    ('X_TWITTER',          'X / Twitter',         'RESTRICTED_OR_PAID', 'UNAVAILABLE_PAID_ONLY', TRUE,
        'A fonte X / Twitter está temporariamente indisponível devido a restrições regionais ou exigência de acesso pago da API externa. O ranking abaixo segue operando com as fontes públicas gratuitas ativas.', NOW())
ON CONFLICT (source_code) DO NOTHING;

CREATE TABLE pl_social_signal (
    id                   UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    asset_symbol         VARCHAR(24)   NOT NULL UNIQUE,
    asset_name           VARCHAR(120)  NOT NULL,
    rank_position        INTEGER       NOT NULL CHECK (rank_position >= 1),
    mention_count        INTEGER       NOT NULL CHECK (mention_count >= 0),
    interaction_count    BIGINT        NOT NULL CHECK (interaction_count >= 0),
    engagement_score     NUMERIC(10,4) NOT NULL CHECK (engagement_score >= 0),
    activity_delta_pct   NUMERIC(10,4) NULL,
    trending_rank        INTEGER       NULL CHECK (trending_rank IS NULL OR trending_rank >= 1),
    contributing_sources TEXT[]        NOT NULL,
    snapshot_at          TIMESTAMPTZ   NOT NULL,
    stale                BOOLEAN       NOT NULL DEFAULT FALSE,
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_pl_social_signal_rank
    ON pl_social_signal (rank_position ASC);

CREATE INDEX idx_pl_social_signal_engagement
    ON pl_social_signal (engagement_score DESC);

CREATE INDEX idx_pl_social_signal_delta
    ON pl_social_signal (activity_delta_pct DESC NULLS LAST);

CREATE TABLE pl_social_influencer (
    id                UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    signal_id         UUID          NOT NULL REFERENCES pl_social_signal(id) ON DELETE CASCADE,
    asset_symbol      VARCHAR(24)   NOT NULL,
    source_network    VARCHAR(32)   NOT NULL,
    profile_handle    VARCHAR(120)  NOT NULL,
    display_name      VARCHAR(160)  NOT NULL,
    profile_url       VARCHAR(500)  NOT NULL CHECK (profile_url LIKE 'https://%'),
    follower_count    BIGINT        NOT NULL DEFAULT 0 CHECK (follower_count >= 0),
    interaction_total BIGINT        NOT NULL DEFAULT 0 CHECK (interaction_total >= 0),
    mention_count     INTEGER       NOT NULL DEFAULT 1 CHECK (mention_count >= 1),
    relevance_score   NUMERIC(10,4) NOT NULL CHECK (relevance_score >= 0),
    captured_at       TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uq_pl_social_influencer_signal_net_handle UNIQUE (signal_id, source_network, profile_handle)
);

CREATE INDEX idx_pl_social_influencer_asset_rel
    ON pl_social_influencer (asset_symbol, relevance_score DESC);

GRANT SELECT, INSERT, UPDATE, DELETE ON pl_social_source_status, pl_social_signal, pl_social_influencer TO app_user;
