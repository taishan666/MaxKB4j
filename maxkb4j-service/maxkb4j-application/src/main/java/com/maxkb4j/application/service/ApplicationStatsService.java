package com.maxkb4j.application.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.maxkb4j.application.dto.ChatQueryDTO;
import com.maxkb4j.application.excel.TokenUsageExcel;
import com.maxkb4j.application.excel.TopQuestionsExcel;
import com.maxkb4j.application.mapper.ApplicationChatMapper;
import com.maxkb4j.application.vo.ApplicationStatisticsVO;
import com.maxkb4j.application.vo.TokenAndChatRecordCountVO;
import com.maxkb4j.common.util.DateTimeUtil;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@RequiredArgsConstructor
@Service
public class ApplicationStatsService {

    /**
     * 热门提问排行 Excel 文件名（同时用作 sheet 名）。
     */
    private static final String TOP_QUESTIONS_FILE_NAME = "热门提问";
    private static final String TOKEN_USAGE_FILE_NAME = "Token消耗排行";
    private static final String EXCEL_CONTENT_TYPE = "application/vnd.ms-excel";
    private static final String EXCEL_FILE_SUFFIX = ".xlsx";
    private static final String ASKER_USERNAME_FIELD = "username";
    private static final String DEFAULT_USERNAME = "-";
    private static final String RATIO_PATTERN = "%.1f%%";
    private static final String AVG_PATTERN = "%.1f";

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

    /**
     * 用户 Token 消耗排行：按 chat_user_id / chat_user_type / asker 聚合，按 total_tokens 降序分页。
     */
    public IPage<TokenAndChatRecordCountVO> getTokenUsage(String appId, int current, int size, ChatQueryDTO query) {
        IPage<TokenAndChatRecordCountVO> page = buildPage(current, size);
        if (!hasDateRange(query)) {
            return page;
        }
        return normalizePage(applicationChatMapper.userTokenUsage(page, appId, query), current, size);
    }

    /**
     * 用户 Token 消耗排行全量数据导出为 Excel（按 total_tokens 降序）。
     */
    public void exportTokenUsage(String appId, ChatQueryDTO query, HttpServletResponse response) throws IOException {
        List<TokenAndChatRecordCountVO> records = applicationChatMapper.userTokenUsageExport(appId, query);
        int tokensTotal = tokensCount(appId, query);

        prepareExcelResponse(response, TOKEN_USAGE_FILE_NAME);

        List<TokenUsageExcel> rows = new ArrayList<>(records.size());
        int rank = 1;
        for (TokenAndChatRecordCountVO dto : records) {
            TokenUsageExcel row = new TokenUsageExcel();
            row.setRank(rank++);
            JSONObject asker = dto.getAsker();
            String username = asker == null ? null : asker.getString(ASKER_USERNAME_FIELD);
            row.setUsername(username == null || username.isEmpty() ? DEFAULT_USERNAME : username);
            row.setTotalTokens(dto.getTotalTokens());
            row.setTokenRatio(formatRatio(dto.getTotalTokens(), tokensTotal));
            row.setChatRecordCount(dto.getChatRecordCount());
            row.setAvgTokensPerChat(formatAvg(dto.getTotalTokens(), dto.getChatRecordCount()));
            rows.add(row);
        }
        EasyExcel.write(response.getOutputStream(), TokenUsageExcel.class)
                .sheet(TOKEN_USAGE_FILE_NAME)
                .doWrite(rows);
    }

    /**
     * 热门提问排行：按 chat_user_id / chat_user_type / asker 聚合，按 chat_record_count 降序分页。
     */
    public IPage<TokenAndChatRecordCountVO> topQuestions(String appId, int current, int size, ChatQueryDTO query) {
        IPage<TokenAndChatRecordCountVO> page = buildPage(current, size);
        if (!hasDateRange(query)) {
            return page;
        }
        return normalizePage(applicationChatMapper.topQuestions(page, appId, query), current, size);
    }

    /**
     * 热门提问排行全量数据导出为 Excel（按 chat_record_count 降序）。
     */
    public void exportTopQuestions(String appId, ChatQueryDTO query, HttpServletResponse response) throws IOException {
        List<TokenAndChatRecordCountVO> records = applicationChatMapper.topQuestionsExport(appId, query);
        int chatRecordTotal = chatRecordCount(appId, query);

        prepareExcelResponse(response, TOP_QUESTIONS_FILE_NAME);

        List<TopQuestionsExcel> rows = new ArrayList<>(records.size());
        int rank = 1;
        for (TokenAndChatRecordCountVO dto : records) {
            TopQuestionsExcel row = new TopQuestionsExcel();
            row.setRank(rank++);
            JSONObject asker = dto.getAsker();
            String username = asker == null ? null : asker.getString(ASKER_USERNAME_FIELD);
            row.setUsername(username == null || username.isEmpty() ? DEFAULT_USERNAME : username);
            row.setChatRecordCount(dto.getChatRecordCount());
            row.setChatRatio(formatRatio(dto.getChatRecordCount(), chatRecordTotal));
            row.setTotalTokens(dto.getTotalTokens());
            row.setAvgTokensPerChat(formatAvg(dto.getTotalTokens(), dto.getChatRecordCount()));
            rows.add(row);
        }
        EasyExcel.write(response.getOutputStream(), TopQuestionsExcel.class)
                .sheet(TOP_QUESTIONS_FILE_NAME)
                .doWrite(rows);
    }

    private static void prepareExcelResponse(HttpServletResponse response, String fileName) {
        response.setContentType(EXCEL_CONTENT_TYPE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8);
        response.setHeader("Content-disposition", "attachment;filename=" + encodedFileName + EXCEL_FILE_SUFFIX);
    }

    private static String formatRatio(Integer value, int total) {
        if (value == null || value == 0 || total <= 0) {
            return String.format(Locale.ROOT, RATIO_PATTERN, 0.0);
        }
        return String.format(Locale.ROOT, RATIO_PATTERN, value * 100.0 / total);
    }

    private static String formatAvg(Integer numerator, Integer denominator) {
        if (numerator == null || denominator == null || denominator == 0) {
            return String.format(Locale.ROOT, AVG_PATTERN, 0.0);
        }
        return String.format(Locale.ROOT, AVG_PATTERN, numerator * 1.0 / denominator);
    }

    private IPage<TokenAndChatRecordCountVO> buildPage(int current, int size) {
        return new Page<>(Math.max(current, 1), Math.max(size, 1));
    }

    private boolean hasDateRange(ChatQueryDTO query) {
        return Objects.nonNull(query)
                && StringUtils.hasText(query.getStartTime())
                && StringUtils.hasText(query.getEndTime());
    }

    private IPage<TokenAndChatRecordCountVO> normalizePage(IPage<TokenAndChatRecordCountVO> result,
                                                           int current, int size) {
        if (Objects.isNull(result)) {
            return buildPage(current, size);
        }
        if (Objects.isNull(result.getRecords())) {
            result.setRecords(new ArrayList<>());
        }
        return result;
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
