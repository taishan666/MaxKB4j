package com.maxkb4j.common.interceptor;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.jwt.StpLogicJwtForStateless;
import cn.dev33.satoken.jwt.exception.SaJwtException;
import cn.dev33.satoken.stp.StpLogic;
import com.maxkb4j.common.cache.UserTokenRevokeCache;
import com.maxkb4j.common.context.ThreadLocalUserContext;
import com.maxkb4j.common.context.UserIdentity;
import com.maxkb4j.common.util.StpKit;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;
import java.util.Set;

/**
 * 请求身份解析拦截器。
 * <p>在请求开始时从 sa-token 解析当前登录身份(ADMIN 或 USER),写入 {@link ThreadLocalUserContext},
 * 使业务层可通过 {@link com.maxkb4j.common.context.UserContext} 获取当前用户,而无需直接依赖 sa-token。
 *
 * <p>解析策略(按请求路径决定候选会话的优先级):
 * <ol>
 *   <li>chat 路径({@code /chat/**}):优先解析 {@link StpKit#USER},避免同浏览器同时登录 ADMIN+USER 时误判为 ADMIN。</li>
 *   <li>其他路径:优先解析 {@link StpKit#ADMIN},ADMIN 未命中时再回退 USER。</li>
 * </ol>
 * 候选会话按顺序尝试:当前会话未携带令牌、令牌无效或已过期时视为"该会话未登录",继续尝试下一个候选;
 * 一旦命中即停止,保证同一次请求只解析出一个身份。
 *
 * <p>本拦截器只负责"填充上下文",不承担鉴权(鉴权由 {@code ChatAuthInterceptor}、{@code SaCheckPermAspect} 等负责)。
 * 唯一例外是令牌撤销校验:stateless JWT 下 {@code logout} 无法使已签发令牌失效,
 * 禁用/删除用户后需比对 {@link UserTokenRevokeCache} 中的撤销时间戳,使存量令牌立即失效;
 * 该校验对 ADMIN 与 USER 令牌一视同仁,被撤销令牌抛 TOKEN_FREEZE 异常,不会回退到下一个候选会话。
 * 非认证异常降级为未登录上下文;token 过期、无效等认证异常继续抛出,由全局异常处理器返回明确提示。
 *
 * <p>注册时 order 需大于会话建立方(默认 0),以保证 USER 会话已由 AuthHandler 建立。
 *
 * @author tarzan
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SystemAuthInterceptor implements HandlerInterceptor {

    /**
     * 对话侧请求前缀:该前缀下的请求优先按 USER 会话解析。
     */
    private static final String CHAT_PATH_PREFIX = "/chat/";

    /**
     * 视为"该会话未登录"的令牌状态:未携带令牌、令牌无效、令牌过期。
     * <p>命中这三种状态时继续尝试下一个候选会话;其余状态(如 TOKEN_FREEZE、BE_REPLACED、KICK_OUT)
     * 属于明确的认证失败,直接抛出由全局异常处理器返回提示,避免回退掩盖问题。
     */
    private static final Set<String> ABSENT_TOKEN_TYPES = Set.of(
            NotLoginException.NOT_TOKEN,
            NotLoginException.INVALID_TOKEN,
            NotLoginException.TOKEN_TIMEOUT);

    private final ThreadLocalUserContext userContext;
    private final UserTokenRevokeCache tokenRevokeCache;

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {
        try {
            UserIdentity identity = resolveIdentity(request);
            if (identity != null) {
                userContext.set(identity);
            }
        } catch (NotLoginException | SaJwtException e) {
            throw e;
        } catch (Exception e) {
            // 非认证异常不应影响请求处理,降级为"未登录"上下文
            log.error("解析用户身份失败,降级为未登录: {}", e.getMessage());
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request,
                                HttpServletResponse response,
                                Object handler,
                                Exception ex) {
        // 清理 ThreadLocal,避免线程池复用造成的身份串扰
        userContext.clear();
    }

    /**
     * 按请求路径决定的候选顺序依次解析身份,首个命中的会话即为当前身份。
     */
    private UserIdentity resolveIdentity(HttpServletRequest request) {
        for (StpLogic stpLogic : candidates(request)) {
            UserIdentity identity = resolveIdentity(stpLogic);
            if (identity != null) {
                return identity;
            }
        }
        return null;
    }

    /**
     * 候选会话:chat 路径 USER 优先,其余路径 ADMIN 优先。
     */
    private List<StpLogic> candidates(HttpServletRequest request) {
        return isChatRequest(request)
                ? List.of(StpKit.USER, StpKit.ADMIN)
                : List.of(StpKit.ADMIN, StpKit.USER);
    }

    private boolean isChatRequest(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri != null && uri.startsWith(CHAT_PATH_PREFIX);
    }

    /**
     * 用指定会话解析身份,未登录(未携带/无效/过期令牌)返回 {@code null}。
     */
    private UserIdentity resolveIdentity(StpLogic stpLogic) {
        String tokenValue = stpLogic.getTokenValue();
        if (tokenValue == null || tokenValue.isBlank()) {
            // 未携带令牌,无需解析,交由下一个候选会话
            return null;
        }
        try {
            String userId = stpLogic.getLoginIdAsString();
            // stateless JWT 下禁用/删除用户无法经 logout 失效存量令牌，
            // 按撤销缓存比对令牌签发时间兜底，被撤销令牌抛 TOKEN_FREEZE 异常
            tokenRevokeCache.assertNotRevoked(userId, tokenValue, (StpLogicJwtForStateless) stpLogic);
            return new UserIdentity(userId, tokenValue, stpLogic.getLoginType());
        } catch (NotLoginException e) {
            if (ABSENT_TOKEN_TYPES.contains(e.getType())) {
                return null;
            }
            throw e;
        }
    }

}
