-- ----------------------------
-- 对话用户 API Key（对齐 MaxKB chat_user_api_key 模型）
-- ----------------------------
CREATE TABLE IF NOT EXISTS "public"."chat_user_api_key"
(
    "id"          varchar(50) COLLATE "pg_catalog"."default"    NOT NULL,
    "user_id"     varchar(50) COLLATE "pg_catalog"."default"    NOT NULL,
    "secret_key"  varchar(1024) COLLATE "pg_catalog"."default"  NOT NULL,
    "is_active"   bool                                         NOT NULL DEFAULT true,
    "create_time" timestamp(6)                                 NOT NULL,
    "update_time" timestamp(6)                                 NOT NULL,
    CONSTRAINT "chat_user_api_key_pkey" PRIMARY KEY ("id"),
    CONSTRAINT "chat_user_api_key_secret_key_key" UNIQUE ("secret_key")
);

CREATE INDEX IF NOT EXISTS "chat_user_api_key_user_id" ON "public"."chat_user_api_key" USING btree (
    "user_id" COLLATE "pg_catalog"."default" "pg_catalog"."text_ops" ASC NULLS LAST
    );
