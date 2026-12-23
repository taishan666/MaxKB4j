-- ----------------------------
-- 门户：应用上架标记 + 门户分类（对齐 MaxKB portal 应用模型）
-- ----------------------------
ALTER TABLE "public"."application"
    ADD COLUMN IF NOT EXISTS "is_portal" bool NOT NULL DEFAULT false;

CREATE INDEX IF NOT EXISTS "application_is_portal" ON "public"."application" USING btree (
    "is_portal"
    );

-- ----------------------------
-- Table structure for portal_category
-- ----------------------------
CREATE TABLE IF NOT EXISTS "public"."portal_category"
(
    "id"          varchar(50) COLLATE "pg_catalog"."default" NOT NULL,
    "name"        varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
    "sort_order"  int4                                       NOT NULL DEFAULT 0,
    "create_time" timestamp(6)                               NOT NULL,
    "update_time" timestamp(6)                               NOT NULL,
    CONSTRAINT "portal_category_pkey" PRIMARY KEY ("id"),
    CONSTRAINT "portal_category_name_key" UNIQUE ("name"),
    CONSTRAINT "uniq_portal_category_sort_order" UNIQUE ("sort_order") DEFERRABLE INITIALLY DEFERRED
);

CREATE INDEX IF NOT EXISTS "portal_category_sort_order" ON "public"."portal_category" USING btree (
    "sort_order"
    );

-- ----------------------------
-- Table structure for portal_category_application
-- ----------------------------
CREATE TABLE IF NOT EXISTS "public"."portal_category_application"
(
    "id"             varchar(50) COLLATE "pg_catalog"."default" NOT NULL,
    "category_id"    varchar(50) COLLATE "pg_catalog"."default" NOT NULL,
    "application_id" varchar(50) COLLATE "pg_catalog"."default" NOT NULL,
    "create_time"    timestamp(6)                               NOT NULL,
    "update_time"    timestamp(6)                               NOT NULL,
    CONSTRAINT "portal_category_application_pkey" PRIMARY KEY ("id"),
    CONSTRAINT "uniq_portal_category_application" UNIQUE ("category_id", "application_id"),
    CONSTRAINT "portal_category_application_category_id_fk" FOREIGN KEY ("category_id")
        REFERENCES "public"."portal_category" ("id") ON DELETE CASCADE,
    CONSTRAINT "portal_category_application_application_id_fk" FOREIGN KEY ("application_id")
        REFERENCES "public"."application" ("id") ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS "portal_category_application_category_id" ON "public"."portal_category_application" USING btree (
    "category_id"
    );

CREATE INDEX IF NOT EXISTS "portal_category_application_application_id" ON "public"."portal_category_application" USING btree (
    "application_id"
    );
