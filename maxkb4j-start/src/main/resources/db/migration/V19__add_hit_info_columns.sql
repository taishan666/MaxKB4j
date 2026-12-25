-- ----------------------------
-- 检索命中统计（对齐 MaxKB document/paragraph 的 hit_num、last_hit_time）
-- ----------------------------
ALTER TABLE IF EXISTS "public"."document"
    ADD COLUMN IF NOT EXISTS "hit_num" int4 NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS "public"."document"
    ADD COLUMN IF NOT EXISTS "last_hit_time" timestamp(6);

ALTER TABLE IF EXISTS "public"."paragraph"
    ADD COLUMN IF NOT EXISTS "last_hit_time" timestamp(6);
