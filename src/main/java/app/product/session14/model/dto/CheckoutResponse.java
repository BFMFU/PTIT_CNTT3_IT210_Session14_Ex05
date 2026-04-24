package app.product.session14.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * CheckoutResponse DTO - Kết quả thanh toán đa bên
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CheckoutResponse {
    private boolean success;
    private String message;
    private String orderNumber;
    private Double totalAmount;
    private String status;  // SUCCESS, PARTIAL_FAILED, FAILED
    private String details;  // Chi tiết lỗi (nếu có)
}
