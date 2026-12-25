-- ----------------------------
-- 问题命中统计（对齐 MaxKB problem 的 last_hit_time）
-- ----------------------------
ALTER TABLE IF EXISTS "public"."problem"
    ADD COLUMN IF NOT EXISTS "last_hit_time" timestamp(6);
