package com.yujeong.tusori.common;

public record ApiResponse<T>(String status, String message, T data) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>("SUCCESS", "요청에 성공했습니다.", data);
    }
}
