-- ----------------------------
-- 对话用户语言偏好（对齐 MaxKB chat_user.language）
-- ----------------------------
ALTER TABLE IF EXISTS "public"."chat_user"
    ADD COLUMN IF NOT EXISTS "language" varchar(10) COLLATE "pg_catalog"."default";
