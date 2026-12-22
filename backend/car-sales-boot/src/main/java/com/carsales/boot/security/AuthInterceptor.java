package com.carsales.boot.security;

import com.carsales.core.dto.UserView;
import com.carsales.core.enums.UserRole;
import com.carsales.core.exception.UnauthorizedException;
import com.carsales.core.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

/**
 * 登录与角色拦截器：在进入 Controller 前统一检查“有没有登录、角色够不够”。
 * 这样每个业务方法不用重复写权限判断，销售员直接调用管理员接口也会被拦下。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {
    /** 登录成功后，把当前用户放到 request 的这个属性名里，Controller 可以直接取用。 */
    public static final String CURRENT_USER = "currentUser";
    public static final String CURRENT_TOKEN = "currentToken";

    private final AuthService authService;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(AuthService authService, ObjectMapper objectMapper) {
        this.authService = authService;
        this.objectMapper = objectMapper;
    }

    @Override
    /** 每个 API 请求进入 Controller 前先查令牌和角色；不通过时直接写 401/403 JSON 并结束请求。 */
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 浏览器的跨域预检请求不带令牌，直接放行 OPTIONS。
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        // 第一步：从 Authorization: Bearer xxx 中取出令牌，并查询它对应的用户。
        String token = readToken(request);
        UserView user;
        try {
            user = authService.getCurrentUser(token);
        } catch (UnauthorizedException e) {
            writeError(response, 401, e.getMessage());
            return false;
        }
        request.setAttribute(CURRENT_USER, user);
        request.setAttribute(CURRENT_TOKEN, token);

        // 第二步：查看 Controller 方法或类上有没有 @RequireRole，并检查当前角色是否在允许列表中。
        HandlerMethod method = (HandlerMethod) handler;
        RequireRole required = method.getMethodAnnotation(RequireRole.class);
        if (required == null) {
            required = method.getBeanType().getAnnotation(RequireRole.class);
        }
        if (required != null) {
            boolean allowed = false;
            for (UserRole role : required.value()) {
                if (role == user.getRole()) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                writeError(response, 403, "当前账号没有权限执行此操作");
                return false;
            }
        }
        return true;
    }

    /** 从 Authorization 请求头中截取 Bearer 后面的令牌；没有该前缀时返回 null。 */
    private String readToken(HttpServletRequest request) {
        // Bearer 后面跟着真正的随机令牌，前缀不区分大小写。
        String header = request.getHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return header.substring(7).trim();
        }
        return null;
    }

    /** 设置 HTTP 状态码与 UTF-8 JSON 类型，把错误消息写成 {"message":"..."} 供前端统一显示。 */
    private void writeError(HttpServletResponse response, int status, String message) throws Exception {
        // 拦截器直接向响应写 JSON，保证 401/403 的返回结构与其它接口错误一致。
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(), Collections.singletonMap("message", message));
    }
}
