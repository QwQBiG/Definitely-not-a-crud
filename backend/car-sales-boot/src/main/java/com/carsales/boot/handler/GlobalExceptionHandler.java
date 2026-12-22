package com.carsales.boot.handler;

import com.carsales.core.exception.BusinessException;
import com.carsales.core.exception.ForbiddenException;
import com.carsales.core.exception.UnauthorizedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Collections;
import java.util.Map;

/**
 * 全局异常处理：把各种异常翻译成合适的 HTTP 状态码和一句用户能看懂的中文提示。
 * 页面因此不需要把 Java 异常堆栈直接暴露给使用者。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    /** 业务规则校验失败统一返回 400，并把业务层写好的中文原因原样交给前端。 */
    public ResponseEntity<Map<String, String>> handleBusiness(BusinessException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(UnauthorizedException.class)
    /** 未登录、令牌过期或账号停用返回 401，前端据此清理登录态并回到登录页。 */
    public ResponseEntity<Map<String, String>> handleUnauthorized(UnauthorizedException e) {
        return error(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    /** 已登录但当前角色不允许该操作返回 403。 */
    public ResponseEntity<Map<String, String>> handleForbidden(ForbiddenException e) {
        return error(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    /** 请求体不是合法 JSON、数字字段传了文字等反序列化失败返回 400。 */
    public ResponseEntity<Map<String, String>> handleUnreadable(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "请求内容格式不正确，请检查填写的数据");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    /** 路径变量或查询参数类型不对（如 id 传了字母）返回 400，并指出参数名。 */
    public ResponseEntity<Map<String, String>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return error(HttpStatus.BAD_REQUEST, "参数格式不正确：" + e.getName());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    /** 必需的简单请求参数缺失时返回 400。 */
    public ResponseEntity<Map<String, String>> handleMissingParameter(MissingServletRequestParameterException e) {
        return error(HttpStatus.BAD_REQUEST, "缺少必要参数：" + e.getParameterName());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    /** 上传文件超过 Spring 配置的 10MB 限制时返回 413。 */
    public ResponseEntity<Map<String, String>> handleFileTooLarge(MaxUploadSizeExceededException e) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "上传文件过大，最大允许 10MB");
    }

    @ExceptionHandler(MultipartException.class)
    /** 请求不是规范 multipart 或上传内容损坏时返回 400“文件上传格式不正确”。 */
    public ResponseEntity<Map<String, String>> handleMultipart(MultipartException e) {
        return error(HttpStatus.BAD_REQUEST, "文件上传格式不正确");
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    /** multipart 请求缺少 file 部分时返回 400，并带上缺少的部分名称。 */
    public ResponseEntity<Map<String, String>> handleMissingPart(MissingServletRequestPartException e) {
        return error(HttpStatus.BAD_REQUEST, "缺少上传文件参数：" + e.getRequestPartName());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    /** 访问不存在的接口或静态资源时返回 404，而不是落到 500。 */
    public ResponseEntity<Map<String, String>> handleNotFound(NoResourceFoundException e) {
        return error(HttpStatus.NOT_FOUND, "请求的接口或资源不存在");
    }

    @ExceptionHandler(DuplicateKeyException.class)
    /** 绕过业务层查重后仍撞上数据库唯一索引时返回 400“数据已存在”。 */
    public ResponseEntity<Map<String, String>> handleDuplicate(DuplicateKeyException e) {
        return error(HttpStatus.BAD_REQUEST, "数据已存在，不能重复添加");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    /** 外键、CHECK、超长或超范围等数据库完整性约束失败时返回 400。 */
    public ResponseEntity<Map<String, String>> handleIntegrity(DataIntegrityViolationException e) {
        return error(HttpStatus.BAD_REQUEST, "数据不符合约束，或仍被其它数据引用");
    }

    @ExceptionHandler(RedisConnectionFailureException.class)
    /** Redis 连不上导致登录或鉴权失败时记录错误日志并返回 503，提示检查 Redis。 */
    public ResponseEntity<Map<String, String>> handleRedis(RedisConnectionFailureException e) {
        LOGGER.error("Redis connection failed", e);
        return error(HttpStatus.SERVICE_UNAVAILABLE, "登录服务暂时不可用，请确认 Redis 已启动");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    /** 对只支持 GET 的接口发 POST 等请求方法错误返回 405。 */
    public ResponseEntity<Map<String, String>> handleMethod(HttpRequestMethodNotSupportedException e) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "该接口不支持这种请求方式");
    }

    @ExceptionHandler(Exception.class)
    /** 以上都没有匹配到的未预期异常：服务端记录完整堆栈，对前端只返回通用 500 文案。 */
    public ResponseEntity<Map<String, String>> handleOther(Exception e) {
        LOGGER.error("Unexpected server error", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "服务器处理失败，请稍后重试");
    }

    /** 统一组装状态码和 {"message":"..."} 响应体；消息为空时使用 HTTP 标准短语。 */
    private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        String text = message == null || message.trim().isEmpty() ? status.getReasonPhrase() : message;
        return ResponseEntity.status(status).body(Collections.singletonMap("message", text));
    }
}
