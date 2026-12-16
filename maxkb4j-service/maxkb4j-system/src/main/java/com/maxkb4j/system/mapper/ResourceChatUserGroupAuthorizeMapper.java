package com.maxkb4j.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.maxkb4j.system.entity.ResourceChatUserGroupAuthorizeEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ResourceChatUserGroupAuthorizeMapper extends BaseMapper<ResourceChatUserGroupAuthorizeEntity> {

    int insertBatch(@Param("list") List<ResourceChatUserGroupAuthorizeEntity> list);
}
