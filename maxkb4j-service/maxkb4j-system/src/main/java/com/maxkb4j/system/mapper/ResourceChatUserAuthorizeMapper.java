package com.maxkb4j.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.maxkb4j.system.entity.ResourceChatUserAuthorizeEntity;
import com.maxkb4j.system.vo.UserGroupAuthCountVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ResourceChatUserAuthorizeMapper extends BaseMapper<ResourceChatUserAuthorizeEntity> {

    int insertBatch(@Param("list") List<ResourceChatUserAuthorizeEntity> list);

    List<UserGroupAuthCountVO> selectAuthCountByGroup(@Param("resourceType") String resourceType,
                                                      @Param("resourceId") String resourceId,
                                                      @Param("userGroupIds") List<String> userGroupIds);
}
