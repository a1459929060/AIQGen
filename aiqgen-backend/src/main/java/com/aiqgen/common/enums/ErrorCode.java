package com.aiqgen.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 错误码枚举：前后端共用，新增必须登记到《05-前后端开发约束规范》2.3 错误码表
 */
@Getter
@AllArgsConstructor
public enum ErrorCode {

    OK(0, "成功", HttpStatus.OK),

    PARAM_ERROR(40000, "参数校验失败", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(40100, "未登录", HttpStatus.UNAUTHORIZED),
    TOKEN_INVALID(40101, "登录状态已失效", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(40300, "无权限执行该操作", HttpStatus.FORBIDDEN),
    NOT_FOUND(40400, "资源不存在", HttpStatus.NOT_FOUND),
    CONFLICT(40900, "操作冲突", HttpStatus.CONFLICT),
    QUOTA_EXCEEDED(42900, "调用配额已用尽", HttpStatus.TOO_MANY_REQUESTS),

    SYSTEM_ERROR(50000, "系统内部错误", HttpStatus.INTERNAL_SERVER_ERROR),
    LLM_CALL_FAILED(50010, "大模型调用失败", HttpStatus.INTERNAL_SERVER_ERROR),
    LLM_TIMEOUT(50020, "大模型调用超时", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String defaultMessage;
    private final HttpStatus httpStatus;
}
