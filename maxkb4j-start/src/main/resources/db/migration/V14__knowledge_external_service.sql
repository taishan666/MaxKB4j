-- 知识库外部检索服务配置，与 MaxKB 保持一致：默认关闭。
-- 可空：历史知识库没有该列时按未开启处理。
ALTER TABLE "public"."knowledge"
    ADD COLUMN IF NOT EXISTS "external_service" jsonb DEFAULT '{"enabled": false}'::jsonb;
