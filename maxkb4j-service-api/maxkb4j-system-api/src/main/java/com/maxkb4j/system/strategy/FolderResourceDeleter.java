package com.maxkb4j.system.strategy;

/**
 * 文件夹资源清理扩展点。
 *
 * <p>文件夹删除前，需要先清理该文件夹下的资源，避免资源成为孤儿数据。
 * 由于各资源表分散在业务模块（应用/知识库/工具等），system 模块无法直接访问，
 * 因此由各业务模块实现本接口并注册为 Spring Bean，system 模块在运行期按资源类型分发调用。</p>
 *
 * @author tarzan
 */
public interface FolderResourceDeleter {

    /**
     * 支持的资源类型，取值与 {@link com.maxkb4j.system.constant.AuthTargetType} 保持一致。
     */
    String resourceType();

    /**
     * 删除指定文件夹下当前登录用户有「管理」权限的资源；无管理权限的资源保持不动。
     *
     * @param folderId 文件夹 ID
     */
    void deleteByFolderId(String folderId);
}
