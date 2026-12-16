package com.maxkb4j.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.maxkb4j.application.dto.ChatQueryDTO;
import com.maxkb4j.application.mapper.ApplicationChatMapper;
import com.maxkb4j.application.vo.ApplicationStatisticsVO;
import com.maxkb4j.common.util.DateTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@RequiredArgsConstructor
@Service
public class ApplicationStatsService {

    private final ApplicationChatMapper applicationChatMapper;
    private final ApplicationChatUserStatsService chatUserStatsService;
    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public List<ApplicationStatisticsVO> applicationStats(String appId, ChatQueryDTO query) {
        List<ApplicationStatisticsVO> result = new ArrayList<>();
        if (Objects.isNull(query.getStartTime()) || Objects.isNull(query.getEndTime())) {
            return result;
        }
        List<ApplicationStatisticsVO> list = applicationChatMapper.statistics(appId, query);
        List<ApplicationStatisticsVO> accessClientList = chatUserStatsService.getCustomerCountTrend(appId, query);
        // 将字符串解析为LocalDate对象
        LocalDate startDate = DateTimeUtil.parseDate(query.getStartTime());
        LocalDate endDate = DateTimeUtil.parseDate(query.getEndTime());
        // 遍历从开始日期到结束日期之间的所有日期
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            String day = date.format(formatter);
            ApplicationStatisticsVO vo = getApplicationStatisticsVO(list, day);
            vo.setCustomerAddedCount(getCustomerAddedCount(accessClientList, day));
            result.add(vo);
        }
        return result;
    }

    public ApplicationStatisticsVO getApplicationStatisticsVO(List<ApplicationStatisticsVO> list, String day) {
        if (!CollectionUtils.isEmpty(list)) {
            Optional<ApplicationStatisticsVO> optional = list.stream().filter(e -> e.getDay().equals(day)).findFirst();
            if (optional.isPresent()) {
                return optional.get();
            }
        }
        ApplicationStatisticsVO vo = new ApplicationStatisticsVO();
        vo.setDay(day);
        vo.setStarNum(0);
        vo.setTokensNum(0);
        vo.setCustomerNum(0);
        vo.setChatRecordCount(0);
        vo.setTrampleNum(0);
        return vo;
    }

    public int getCustomerAddedCount(List<ApplicationStatisticsVO> list, String day) {
        if (!CollectionUtils.isEmpty(list)) {
            Optional<ApplicationStatisticsVO> optional = list.stream().filter(e -> e.getDay().equals(day)).findFirst();
            if (optional.isPresent()) {
                // customerAddedCount 为 Integer，判空避免自动拆箱 NPE
                Integer count = optional.get().getCustomerAddedCount();
                return count == null ? 0 : count;
            }
        }
        return 0;
    }

    public IPage<ApplicationStatisticsVO> getTokenUsage(String appId, int current, int size, ChatQueryDTO query) {
        IPage<ApplicationStatisticsVO> page = new Page<>(current, size);
        if (Objects.isNull(query.getStartTime()) || Objects.isNull(query.getEndTime())) {
            return page;
        }
        // 按用户维度统计 token 消耗
        return applicationChatMapper.userTokenUsage(page, appId, query);
    }

    public IPage<ApplicationStatisticsVO> topQuestions(String appId, int current, int size, ChatQueryDTO query) {
        IPage<ApplicationStatisticsVO> page = new Page<>(current, size);
        if (Objects.isNull(query.getStartTime()) || Objects.isNull(query.getEndTime())) {
            return page;
        }
        return applicationChatMapper.topQuestions(page, appId, query);
    }

    /**
     * 时间范围内应用的聊天记录总数（null -> 0）。
     */
    public int chatRecordCount(String appId, ChatQueryDTO query) {
        if (Objects.isNull(query) || Objects.isNull(query.getStartTime()) || Objects.isNull(query.getEndTime())
                || query.getStartTime().isEmpty() || query.getEndTime().isEmpty()) {
            return 0;
        }
        Integer count = applicationChatMapper.chatRecordCount(appId, query);
        return count == null ? 0 : count;
    }

    /**
     * 时间范围内应用的 Token 总数（null -> 0）。
     */
    public int tokensCount(String appId, ChatQueryDTO query) {
        if (Objects.isNull(query) || Objects.isNull(query.getStartTime()) || Objects.isNull(query.getEndTime())
                || query.getStartTime().isEmpty() || query.getEndTime().isEmpty()) {
            return 0;
        }
        Integer count = applicationChatMapper.tokensCount(appId, query);
        return count == null ? 0 : count;
    }
}
