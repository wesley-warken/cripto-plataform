-- V001: Shared PostgreSQL 18 + TimescaleDB extensions and non-superuser app_user role (NOBYPASSRLS)

CREATE EXTENSION IF NOT EXISTS timescaledb;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'app_user') THEN
        CREATE ROLE app_user LOGIN PASSWORD 'app_user'
            NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOBYPASSRLS;
    ELSE
        ALTER ROLE app_user WITH NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOBYPASSRLS;
    END IF;
EXCEPTION
    WHEN insufficient_privilege THEN
        -- Role already provisioned by cluster bootstrap (infra/db/init/01-init-roles-extensions.sql)
        NULL;
END
$$;

GRANT USAGE ON SCHEMA public TO app_user;
