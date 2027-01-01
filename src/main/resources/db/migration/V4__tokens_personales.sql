-- Tokens con los que una IA entra en /mcp en nombre de un usuario.
-- Se guarda solo la huella SHA-256: el token completo se muestra una vez, al crearlo.
CREATE TABLE api_tokens (
    id           BIGSERIAL    PRIMARY KEY,
    user_id      BIGINT       NOT NULL CONSTRAINT fk_api_token_user REFERENCES users (id) ON DELETE CASCADE,
    name         VARCHAR(100) NOT NULL,
    token_hash   VARCHAR(64)  NOT NULL CONSTRAINT uk_api_token_hash UNIQUE,
    created_at   TIMESTAMP    NOT NULL,
    expires_at   TIMESTAMP    NOT NULL,
    last_used_at TIMESTAMP
);
