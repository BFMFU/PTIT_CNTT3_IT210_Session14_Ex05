package app.product.session14.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * CartItem DTO - Thông tin sản phẩm trong giỏ hàng
 */
@Data
@AllArgsConstructor
public class CartItem {
    private Long productId;
    private String productName;
    private String vendorName;
    private Double unitPrice;
    private Integer quantity;

    public Double getSubtotal() {
        return unitPrice * quantity;
    }
}
