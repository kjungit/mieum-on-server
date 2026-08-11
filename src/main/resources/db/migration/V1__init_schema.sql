-- 초기 베이스라인 스키마. src/main/java/.../domain/*/entity의 현재 매핑을 그대로 반영한다.
-- ddl-auto: validate가 기동 시 이 스키마와 Entity 매핑이 일치하는지 검증한다.

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    nickname VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL,
    withdrawn_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE user_oauth_accounts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    provider VARCHAR(20) NOT NULL,
    provider_user_id VARCHAR(255) NOT NULL,
    linked_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_user_oauth_accounts_provider UNIQUE (provider, provider_user_id)
);

CREATE TABLE ingredients (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    type VARCHAR(20) NOT NULL,
    description TEXT,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE ingredient_aliases (
    id BIGSERIAL PRIMARY KEY,
    ingredient_id BIGINT NOT NULL REFERENCES ingredients(id),
    alias_name VARCHAR(255) NOT NULL UNIQUE
);
CREATE INDEX idx_ingredient_aliases_ingredient_id ON ingredient_aliases(ingredient_id);

CREATE TABLE ingredient_rules (
    id BIGSERIAL PRIMARY KEY,
    ingredient_id BIGINT NOT NULL REFERENCES ingredients(id),
    rule_type VARCHAR(20) NOT NULL,
    min_age_month INTEGER,
    threshold_value VARCHAR(255),
    severity VARCHAR(10) NOT NULL,
    description TEXT
);
CREATE INDEX idx_ingredient_rules_ingredient_id ON ingredient_rules(ingredient_id);

CREATE TABLE analysis_evidences (
    id BIGSERIAL PRIMARY KEY,
    ingredient_rule_id BIGINT NOT NULL REFERENCES ingredient_rules(id),
    title VARCHAR(255) NOT NULL,
    source_org VARCHAR(255) NOT NULL,
    source_url VARCHAR(255),
    description TEXT
);
CREATE INDEX idx_analysis_evidences_ingredient_rule_id ON analysis_evidences(ingredient_rule_id);

CREATE TABLE children (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    name VARCHAR(255) NOT NULL,
    birth_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_children_user_id ON children(user_id);

CREATE TABLE child_allergies (
    id BIGSERIAL PRIMARY KEY,
    child_id BIGINT NOT NULL REFERENCES children(id),
    ingredient_id BIGINT NOT NULL REFERENCES ingredients(id),
    status VARCHAR(20) NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_child_allergies_child_ingredient UNIQUE (child_id, ingredient_id)
);
CREATE INDEX idx_child_allergies_ingredient_id ON child_allergies(ingredient_id);

CREATE TABLE child_caution_ingredients (
    id BIGSERIAL PRIMARY KEY,
    child_id BIGINT NOT NULL REFERENCES children(id),
    ingredient_id BIGINT NOT NULL REFERENCES ingredients(id),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_child_caution_ingredients_child_ingredient UNIQUE (child_id, ingredient_id)
);
CREATE INDEX idx_child_caution_ingredients_ingredient_id ON child_caution_ingredients(ingredient_id);

CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    barcode VARCHAR(255) UNIQUE,
    name VARCHAR(255) NOT NULL,
    manufacturer VARCHAR(255) NOT NULL,
    brand VARCHAR(255),
    category VARCHAR(255),
    image_url VARCHAR(255),
    source VARCHAR(20) NOT NULL,
    external_id VARCHAR(255),
    recommended_age_month INTEGER,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_products_manufacturer ON products(manufacturer);
CREATE INDEX idx_products_category ON products(category);

CREATE TABLE product_ingredients (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    ingredient_id BIGINT NOT NULL REFERENCES ingredients(id),
    display_order INTEGER NOT NULL,
    CONSTRAINT uk_product_ingredients_product_ingredient UNIQUE (product_id, ingredient_id)
);
CREATE INDEX idx_product_ingredients_ingredient_id ON product_ingredients(ingredient_id);

CREATE TABLE nutritions (
    product_id BIGINT PRIMARY KEY REFERENCES products(id),
    basis VARCHAR(20) NOT NULL,
    calories INTEGER,
    carbohydrate NUMERIC(8, 2),
    sugar NUMERIC(8, 2),
    protein NUMERIC(8, 2),
    fat NUMERIC(8, 2),
    sodium NUMERIC(8, 2)
);

CREATE TABLE favorites (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    product_id BIGINT NOT NULL REFERENCES products(id),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_favorites_user_product UNIQUE (user_id, product_id)
);
CREATE INDEX idx_favorites_product_id ON favorites(product_id);

CREATE TABLE recent_views (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    product_id BIGINT NOT NULL REFERENCES products(id),
    viewed_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_recent_views_user_product UNIQUE (user_id, product_id)
);
CREATE INDEX idx_recent_views_product_id ON recent_views(product_id);

CREATE TABLE raw_ingredient_scans (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    child_id BIGINT REFERENCES children(id),
    image_url VARCHAR(255) NOT NULL,
    ocr_raw_text TEXT,
    matched_product_id BIGINT REFERENCES products(id),
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_raw_ingredient_scans_user_id ON raw_ingredient_scans(user_id);
CREATE INDEX idx_raw_ingredient_scans_child_id ON raw_ingredient_scans(child_id);

CREATE TABLE raw_ingredient_scan_items (
    id BIGSERIAL PRIMARY KEY,
    raw_ingredient_scan_id BIGINT NOT NULL REFERENCES raw_ingredient_scans(id),
    raw_text VARCHAR(255) NOT NULL,
    ingredient_id BIGINT REFERENCES ingredients(id),
    match_status VARCHAR(20) NOT NULL,
    display_order INTEGER NOT NULL
);
CREATE INDEX idx_raw_ingredient_scan_items_scan_id ON raw_ingredient_scan_items(raw_ingredient_scan_id);
CREATE INDEX idx_raw_ingredient_scan_items_ingredient_id ON raw_ingredient_scan_items(ingredient_id);

CREATE TABLE ai_explanations (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    analysis_hash VARCHAR(255) NOT NULL UNIQUE,
    explanation_text TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_ai_explanations_product_id ON ai_explanations(product_id);

CREATE TABLE intake_records (
    id BIGSERIAL PRIMARY KEY,
    child_id BIGINT NOT NULL REFERENCES children(id),
    product_id BIGINT REFERENCES products(id),
    meal_type VARCHAR(20) NOT NULL,
    recorded_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_intake_records_child_id ON intake_records(child_id);
CREATE INDEX idx_intake_records_product_id ON intake_records(product_id);
