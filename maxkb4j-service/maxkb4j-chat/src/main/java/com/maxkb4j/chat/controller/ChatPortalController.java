package com.maxkb4j.chat.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.vo.PortalApplicationCategoryVO;
import com.maxkb4j.application.vo.PortalApplicationConversationVO;
import com.maxkb4j.application.vo.PortalApplicationVO;
import com.maxkb4j.application.vo.PortalConversationVO;
import com.maxkb4j.chat.service.ChatPortalService;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.system.dto.PortalProfile;
import com.maxkb4j.system.service.IPortalApi;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "MaxKB4J开放接口")
@RestController
@RequestMapping(AppConst.CHAT_API_V3)
@RequiredArgsConstructor
public class ChatPortalController {

    private final IPortalApi portalApi;

    private final ChatPortalService chatPortalService;


    /**
     * 获取门户认证信息（登录页所需）。
     * <p>门户未开启公开访问时返回 404，与 MaxKB 的 PortalAuthProfile 保持一致。</p>
     */
    @Hidden
    @GetMapping("/portal/profile")
    public R<PortalProfile> portalProfile(HttpServletResponse response) {
        PortalProfile profile = portalApi.profile();
        if (profile == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return R.fail(HttpServletResponse.SC_NOT_FOUND, "portal.public.access.disabled");
        }
        return R.data(profile);
    }

    /**
     * 门户已上架应用分类页签（首项为「全部」）。
     */
    @Hidden
    @GetMapping("/portal/application/category")
    public R<List<PortalApplicationCategoryVO>> portalApplicationCategory() {
        return R.data(chatPortalService.categories());
    }

    /**
     * 分页查询门户已上架应用。
     *
     * @param query 查询参数：name（应用名称）、category_id / categoryId（门户分类ID）
     */
    @Hidden
    @GetMapping("/portal/application/{currentPage}/{pageSize}")
    public R<IPage<PortalApplicationVO>> portalApplication(@PathVariable int currentPage, @PathVariable int pageSize,
                                                           @RequestParam Map<String, String> query) {
        return R.data(chatPortalService.applications(currentPage, pageSize, query));
    }

    /**
     * 分页查询门户历史会话（按应用聚合，附带最近会话）。
     *
     * @param query 查询参数：name（应用名称）、category_id / categoryId（门户分类ID）
     */
    @Hidden
    @GetMapping("/portal/chat/{currentPage}/{pageSize}")
    public R<IPage<PortalApplicationConversationVO>> portalHistoricalConversation(@PathVariable int currentPage,
                                                                                  @PathVariable int pageSize,
                                                                                  @RequestParam Map<String, String> query) {
        return R.data(chatPortalService.historicalConversations(currentPage, pageSize, query));
    }

    /**
     * 分页查询指定应用下的门户历史会话。
     *
     * @param query 查询参数：abstract（会话摘要模糊查询）
     */
    @Hidden
    @GetMapping("/portal/chat/{applicationId}/{currentPage}/{pageSize}")
    public R<IPage<PortalConversationVO>> portalConversationQuery(@PathVariable String applicationId,
                                                                  @PathVariable int currentPage,
                                                                  @PathVariable int pageSize,
                                                                  @RequestParam Map<String, String> query) {
        return R.data(chatPortalService.conversations(applicationId, currentPage, pageSize, query));
    }

}
