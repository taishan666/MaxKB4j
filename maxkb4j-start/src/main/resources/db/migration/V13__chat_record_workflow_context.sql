-- 表单暂停时持久化工作流变量上下文（含已结束节点表），续跑时据此恢复上游输出与汇聚状态。
-- 可空：历史记录没有该列，续跑时按缺失处理。
ALTER TABLE "public"."application_chat_record"
    ADD COLUMN IF NOT EXISTS "workflow_context" jsonb;
