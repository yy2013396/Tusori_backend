package com.tusori.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
@Slf4j
public class ApiExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiResponse<Void>> status(ResponseStatusException e) {
        String message = e.getStatusCode().is5xxServerError()
                ? "서비스 요청을 처리할 수 없습니다."
                : e.getReason() == null ? "요청을 확인해주세요." : e.getReason();
        return ResponseEntity.status(e.getStatusCode()).body(new ApiResponse<>("ERROR", message, null));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MissingRequestValueException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<Void>> invalidRequest(Exception e) {
        return ResponseEntity.badRequest().body(new ApiResponse<>("ERROR", "요청 형식을 확인해주세요.", null));
    }

    @ExceptionHandler({IllegalStateException.class, ArithmeticException.class,
            org.springframework.dao.DataAccessException.class})
    public ResponseEntity<ApiResponse<Void>> serverError(Exception e) {
        log.error("서버 처리 실패: {}", e.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiResponse<>("ERROR", "서비스 요청을 처리할 수 없습니다.", null));
    }
}
