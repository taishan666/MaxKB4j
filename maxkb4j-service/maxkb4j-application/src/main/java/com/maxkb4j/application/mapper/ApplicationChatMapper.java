package com.maxkb4j.application.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.ChatQueryDTO;
import com.maxkb4j.application.entity.ApplicationChatEntity;
import com.maxkb4j.application.vo.ApplicationStatisticsVO;
import com.maxkb4j.application.vo.TokenAndChatRecordCountVO;
import com.maxkb4j.application.vo.ChatRecordDetailVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author tarzan
 * @date 2024-12-26 09:50:23
 */
@Mapper
public interface ApplicationChatMapper extends BaseMapper<ApplicationChatEntity> {

    IPage<ApplicationChatEntity> chatLogs(IPage<ApplicationChatEntity> page, @Param("appId") String appId, @Param("query") ChatQueryDTO query);

    List<ChatRecordDetailVO> chatRecordDetail(@Param("appId") String appId, @Param("ids") List<String> ids);

    List<ApplicationStatisticsVO> statistics(String appId, ChatQueryDTO query);

    IPage<TokenAndChatRecordCountVO> userTokenUsage(IPage<TokenAndChatRecordCountVO> page, String appId, ChatQueryDTO query);

    /**
     * 用户 Token 消耗排行全量数据（导出用，不分页）。
     */
    List<TokenAndChatRecordCountVO> userTokenUsageExport(@Param("appId") String appId, @Param("query") ChatQueryDTO query);

    IPage<TokenAndChatRecordCountVO> topQuestions(IPage<TokenAndChatRecordCountVO> page, String appId, ChatQueryDTO query);

    /**
     * 热门提问排行全量数据（导出用，不分页）。
     */
    List<TokenAndChatRecordCountVO> topQuestionsExport(@Param("appId") String appId, @Param("query") ChatQueryDTO query);

    /**
     * 统计时间范围内指定应用的对话记录数。
     */
    Integer chatRecordCount(@Param("appId") String appId, @Param("query") ChatQueryDTO query);

    /**
     * 统计时间范围内指定应用的 Token 总数（message_tokens + answer_tokens）。
     */
    Integer tokensCount(@Param("appId") String appId, @Param("query") ChatQueryDTO query);
}
