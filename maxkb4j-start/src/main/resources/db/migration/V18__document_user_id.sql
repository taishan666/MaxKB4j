-- ----------------------------
-- 文档创建人（与知识库创建人对齐，历史数据按知识库创建人回填）
-- ----------------------------
ALTER TABLE "public"."document"
    ADD COLUMN IF NOT EXISTS "user_id" varchar(50) COLLATE "pg_catalog"."default";

UPDATE "public"."document" d
SET "user_id" = k."user_id"
FROM "public"."knowledge" k
WHERE d."knowledge_id" = k."id"
  AND d."user_id" IS NULL;
