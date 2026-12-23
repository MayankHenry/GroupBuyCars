-- GroupBuy Cars: full schema (Day 1). Later weekends build features on top of these tables.

CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name     VARCHAR(120) NOT NULL,
    email         VARCHAR(255) NOT NULL UNIQUE,
    phone         VARCHAR(20)  UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('CUSTOMER', 'DEALER', 'ADMIN')),
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE brands (
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE
);

CREATE TABLE car_models (
    id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    brand_id  BIGINT      NOT NULL REFERENCES brands(id),
    name      VARCHAR(80) NOT NULL,
    body_type VARCHAR(30) NOT NULL,
    seating   INT         NOT NULL,
    image_url VARCHAR(500),
    UNIQUE (brand_id, name)
);

CREATE TABLE variants (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    model_id           BIGINT        NOT NULL REFERENCES car_models(id),
    name               VARCHAR(80)   NOT NULL,
    fuel_type          VARCHAR(20)   NOT NULL CHECK (fuel_type IN ('PETROL','DIESEL','CNG','EV','HYBRID')),
    transmission       VARCHAR(20)   NOT NULL CHECK (transmission IN ('MANUAL','AUTOMATIC')),
    ex_showroom_price  NUMERIC(12,2) NOT NULL,
    UNIQUE (model_id, name, fuel_type, transmission)
);

CREATE TABLE dealers (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id           BIGINT       NOT NULL UNIQUE REFERENCES users(id),
    dealership_name   VARCHAR(160) NOT NULL,
    contact_person    VARCHAR(120) NOT NULL,
    phone             VARCHAR(20)  NOT NULL,
    email             VARCHAR(255) NOT NULL,
    gst_number        VARCHAR(20)  NOT NULL,
    business_reg_no   VARCHAR(50),
    address           VARCHAR(400) NOT NULL,
    city              VARCHAR(80)  NOT NULL,
    latitude          DOUBLE PRECISION,
    longitude         DOUBLE PRECISION,
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                      CHECK (status IN ('PENDING','APPROVED','REJECTED','SUSPENDED')),
    verified_at       TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE dealer_brands (
    dealer_id BIGINT NOT NULL REFERENCES dealers(id),
    brand_id  BIGINT NOT NULL REFERENCES brands(id),
    PRIMARY KEY (dealer_id, brand_id)
);

CREATE TABLE purchase_groups (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    variant_id          BIGINT      NOT NULL REFERENCES variants(id),
    city                VARCHAR(80) NOT NULL,
    purchase_timeline   VARCHAR(30) NOT NULL,
    min_size            INT         NOT NULL CHECK (min_size > 0),
    status              VARCHAR(30) NOT NULL DEFAULT 'COLLECTING'
                        CHECK (status IN ('COLLECTING','OPEN_FOR_QUOTES','CLOSED','SELECTION','EXPIRED','CANCELLED')),
    created_by          BIGINT      NOT NULL REFERENCES users(id),
    quote_deadline      TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_groups_match ON purchase_groups (variant_id, city, status);

CREATE TABLE group_members (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    group_id              BIGINT      NOT NULL REFERENCES purchase_groups(id),
    user_id               BIGINT      NOT NULL REFERENCES users(id),
    status                VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','LEFT')),
    consent_share_contact BOOLEAN     NOT NULL DEFAULT FALSE,
    joined_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (group_id, user_id)
);

CREATE TABLE quotations (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    group_id        BIGINT        NOT NULL REFERENCES purchase_groups(id),
    dealer_id       BIGINT        NOT NULL REFERENCES dealers(id),
    status          VARCHAR(20)   NOT NULL DEFAULT 'SUBMITTED'
                    CHECK (status IN ('SUBMITTED','REVISED','WITHDRAWN','EXPIRED')),
    revision_count  INT           NOT NULL DEFAULT 0,
    valid_until     TIMESTAMPTZ   NOT NULL,
    total_on_road   NUMERIC(12,2) NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    UNIQUE (group_id, dealer_id)
);

CREATE TABLE quotation_items (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    quotation_id  BIGINT        NOT NULL REFERENCES quotations(id) ON DELETE CASCADE,
    item_type     VARCHAR(30)   NOT NULL
                  CHECK (item_type IN ('EX_SHOWROOM','REGISTRATION','INSURANCE','WARRANTY',
                                       'ACCESSORY','DEALER_DISCOUNT','MANUFACTURER_DISCOUNT','OTHER')),
    label         VARCHAR(120)  NOT NULL,
    amount        NUMERIC(12,2) NOT NULL
);
CREATE INDEX idx_quotation_items_q ON quotation_items (quotation_id);

CREATE TABLE appointments (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    quotation_id  BIGINT      NOT NULL REFERENCES quotations(id),
    user_id       BIGINT      NOT NULL REFERENCES users(id),
    dealer_id     BIGINT      NOT NULL REFERENCES dealers(id),
    scheduled_at  TIMESTAMPTZ NOT NULL,
    test_drive    BOOLEAN     NOT NULL DEFAULT FALSE,
    status        VARCHAR(20) NOT NULL DEFAULT 'REQUESTED'
                  CHECK (status IN ('REQUESTED','CONFIRMED','CANCELLED','COMPLETED')),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE audit_logs (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_user_id  BIGINT REFERENCES users(id),
    action         VARCHAR(60)  NOT NULL,
    entity_type    VARCHAR(60)  NOT NULL,
    entity_id      BIGINT,
    details        JSONB,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_entity ON audit_logs (entity_type, entity_id);
