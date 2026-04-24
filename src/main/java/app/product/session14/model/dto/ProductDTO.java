package app.product.session14.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * ProductDTO - Thông tin sản phẩm hiển thị
 */
@Data
@AllArgsConstructor
public class ProductDTO {
    private Long id;
    private String productName;
    private String vendorName;
    private Double price;
    private Integer availableStock;
    private String sku;

    public ProductDTO(Long id, String productName, String vendorName, 
                     Double price, Integer availableStock) {
        this.id = id;
        this.productName = productName;
        this.vendorName = vendorName;
        this.price = price;
        this.availableStock = availableStock;
    }
}
