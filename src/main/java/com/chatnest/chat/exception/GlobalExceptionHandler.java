/*Xử lý lỗi tập trung từ controller/ service và đưa ề một định dạng thống nhất là json
* Do trong quá trình bakcend chạy thì lỗi xảy ra ở nhiều nơi: phòng không tồn tại, dữ liệu gửi lên sai; JSON hỏng;...
* slf4j là một framework ghi nhật kts cung cấp sự trừu tượng đơn giản cho nhiều framework khác, cho phép viết mã ghi nhật ký độc lập với triển khai nhật ký cơ bản
giúp dễ chuyển đổi giữa các khung ghi nhật ký khác nhau*/

package com.chatnest.chat.exception;

import com.chatnest.chat.dto.response.ErrorResponse;
import org.slf4j.Logger; // thư viện startter
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

//báo cho Spring class áp dụng cho moijc ontroller và kết quar trả về json
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =  LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(new ErrorResponse(ex.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(new ErrorResponse("VALIDATION_ERROR", msg));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleBadJson(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("BAD_JSON", "Dữ liệu gửi lên không đúng định dạng JSON"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleOther(Exception ex) {
        ex.printStackTrace();
        log.error("Lỗi không xác định", ex);   // chi tiết chỉ ghi log, không trả cho client
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("INTERNAL_ERROR", "Lỗi hệ thống, vui lòng thử lại"));
    }
}