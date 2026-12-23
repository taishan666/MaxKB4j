package com.maxkb4j.application.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.maxkb4j.application.entity.PortalCategoryApplicationEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 门户分类与应用关联 Mapper。
 *
 * @author tarzan
 */
@Mapper
public interface PortalCategoryApplicationMapper extends BaseMapper<PortalCategoryApplicationEntity> {
}
