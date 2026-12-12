-- V006: Shared Unified User Favorites with owner_id + FORCE ROW LEVEL SECURITY

CREATE TABLE sh_user_favorites (
    owner_id   UUID        NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001',
    asset_id   UUID        NOT NULL REFERENCES sh_assets(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (owner_id, asset_id)
);

CREATE INDEX idx_sh_user_favorites_owner
    ON sh_user_favorites (owner_id);

ALTER TABLE sh_user_favorites ENABLE ROW LEVEL SECURITY;
ALTER TABLE sh_user_favorites FORCE ROW LEVEL SECURITY;

CREATE POLICY owner_access ON sh_user_favorites
    AS PERMISSIVE
    FOR ALL
    TO app_user
    USING (owner_id = sh_current_owner_id())
    WITH CHECK (owner_id = sh_current_owner_id());

CREATE POLICY owner_isolation ON sh_user_favorites
    AS RESTRICTIVE
    FOR ALL
    TO app_user
    USING (owner_id = sh_current_owner_id())
    WITH CHECK (owner_id = sh_current_owner_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON sh_user_favorites TO app_user;
