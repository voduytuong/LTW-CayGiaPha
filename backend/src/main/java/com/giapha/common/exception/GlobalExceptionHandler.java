package com.giapha.common.exception;

import com.fasterxml.jackson.databind.JsonMappingException.Reference;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.giapha.common.web.ApiError;
import com.giapha.common.web.ApiResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Đổi mọi lỗi thành phản hồi {success, error: {code, message, details}} (SRS 5.6, Bảng 5.4). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String WRONG_FORMAT = "Giá trị không đúng định dạng";

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleApi(ApiException ex) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(ex.getCode().status());
        if (ex.getRetryAfterSeconds() != null) {
            response.header(HttpHeaders.RETRY_AFTER, ex.getRetryAfterSeconds().toString());
        }
        return response.body(body(ex.getCode(), ex.getMessage(), ex.getDetails()));
    }

    /** Dữ liệu trong thân yêu cầu vi phạm Bean Validation. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> details = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> details.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return invalid(details);
    }

    /** Tham số trên đường dẫn hoặc chuỗi truy vấn vi phạm Bean Validation. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleParameterValidation(HandlerMethodValidationException ex) {
        Map<String, String> details = new LinkedHashMap<>();
        ex.getAllValidationResults().forEach(result -> result.getResolvableErrors().forEach(error ->
                details.putIfAbsent(result.getMethodParameter().getParameterName(), error.getDefaultMessage())));
        return invalid(details);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameter(MissingServletRequestParameterException ex) {
        return invalid(Map.of(ex.getParameterName(), "Thiếu tham số bắt buộc"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return invalid(Map.of(ex.getName(), WRONG_FORMAT));
    }

    /** JSON hỏng, hoặc một trường sai kiểu (ví dụ ngày không theo dạng yyyy-MM-dd). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadableBody(HttpMessageNotReadableException ex) {
        if (ex.getCause() instanceof MismatchedInputException cause && !cause.getPath().isEmpty()) {
            return invalid(Map.of(fieldPath(cause), WRONG_FORMAT));
        }
        return invalid(null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleContentType() {
        return invalid(null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleUploadTooLarge() {
        return handleApi(new ApiException(ErrorCode.FILE_001));
    }

    /** Biểu mẫu tải tệp hỏng, ví dụ thiếu boundary. Tệp quá lớn đã có hàm riêng ở trên. */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiResponse<Void>> handleBrokenMultipart() {
        return invalid(null);
    }

    /** Bảng 5.4 không có mã cho 405, nên gọi sai phương thức cũng trả như API không tồn tại. */
    @ExceptionHandler({NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class})
    public ResponseEntity<ApiResponse<Void>> handleUnknownApi() {
        return handleApi(new ApiException(ErrorCode.NOT_FOUND_001));
    }

    /** Lỗi không lường trước: chi tiết chỉ ghi vào log của máy chủ, không trả cho người gọi. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("Lỗi không lường trước", ex);
        return handleApi(new ApiException(ErrorCode.SERVER_001));
    }

    private static ResponseEntity<ApiResponse<Void>> invalid(Map<String, String> details) {
        return ResponseEntity.status(ErrorCode.VALID_001.status())
                .body(body(ErrorCode.VALID_001, ErrorCode.VALID_001.defaultMessage(), details));
    }

    private static ApiResponse<Void> body(ErrorCode code, String message, Map<String, String> details) {
        return ApiResponse.fail(new ApiError(code.name(), message, details));
    }

    /** Ví dụ: items[0].value. */
    private static String fieldPath(MismatchedInputException ex) {
        return ex.getPath().stream()
                .map(GlobalExceptionHandler::pathSegment)
                .collect(Collectors.joining())
                .substring(1);
    }

    private static String pathSegment(Reference reference) {
        return reference.getFieldName() != null ? "." + reference.getFieldName() : "[" + reference.getIndex() + "]";
    }
}
