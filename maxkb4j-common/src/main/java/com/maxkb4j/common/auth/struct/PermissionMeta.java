package com.maxkb4j.common.auth.struct;

import com.maxkb4j.common.auth.constants.Category;
import com.maxkb4j.common.auth.constants.PermissionScopeConstants;
import com.maxkb4j.common.auth.constants.ResourcePermissionGroup;
import com.maxkb4j.common.auth.constants.RoleConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class PermissionMeta {

    private final List<RoleConstants> roleList;
    private final Category category;
    private final List<ResourcePermissionGroup> resourcePermissionGroupList;
    private final List<PermissionScopeConstants> scope;
    private final boolean isEe;
    /**
     * 角色 -> 分类 覆盖表；未列出的角色默认归入 OTHER
     */
    private final Map<String, Category> roleCategoryMap;

    private PermissionMeta(Builder builder) {
        this.roleList = builder.roleList;
        this.category = builder.category;
        this.resourcePermissionGroupList = builder.resourcePermissionGroupList;
        this.scope = builder.scope;
        this.isEe = builder.isEe;
        this.roleCategoryMap = builder.roleCategoryMap;
    }

    public static Builder builder() {
        return new Builder();
    }

    public List<RoleConstants> getRoleList() {
        return roleList;
    }

    public Category getCategory() {
        return category;
    }

    public List<ResourcePermissionGroup> getResourcePermissionGroupList() {
        return resourcePermissionGroupList;
    }

    public List<PermissionScopeConstants> getScope() {
        return scope;
    }

    public boolean isEe() {
        return isEe;
    }

    public Map<String, Category> getRoleCategoryMap() {
        return roleCategoryMap;
    }

    public static class Builder {

        private List<RoleConstants> roleList = new ArrayList<>();
        private Category category;
        private List<ResourcePermissionGroup> resourcePermissionGroupList;
        private List<PermissionScopeConstants> scope = new ArrayList<>();
        private boolean isEe = true;
        private Map<String, Category> roleCategoryMap;

        public Builder roleList(List<RoleConstants> roleList) {
            this.roleList = roleList;
            return this;
        }

        public Builder category(Category category) {
            this.category = category;
            return this;
        }

        public Builder resourcePermissionGroupList(List<ResourcePermissionGroup> resourcePermissionGroupList) {
            this.resourcePermissionGroupList = resourcePermissionGroupList;
            return this;
        }

        public Builder scope(List<PermissionScopeConstants> scope) {
            this.scope = scope;
            return this;
        }

        public Builder isEe(boolean isEe) {
            this.isEe = isEe;
            return this;
        }

        public Builder roleCategoryMap(Map<String, Category> roleCategoryMap) {
            this.roleCategoryMap = roleCategoryMap;
            return this;
        }

        public PermissionMeta build() {
            return new PermissionMeta(this);
        }
    }
}
