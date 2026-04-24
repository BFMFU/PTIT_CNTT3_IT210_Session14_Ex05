package app.product.session14.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Product Entity - Sản phẩm bán hàng
 * 
 * Mối quan hệ:
 * - Một Product thuộc về một Vendor
 * - Một Product có thể xuất hiện trong nhiều OrderDetail
 */
@Entity
@Table(name = "products")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vendor_id", nullable = false)
    private Long vendorId;

    @Column(name = "product_name", nullable = false)
    private String productName;

    @Column(name = "sku", unique = true, nullable = false)
    private String sku;

    @Column(name = "price", nullable = false)
    private Double price;

    @Column(name = "stock", nullable = false)
    private Integer stock;

    @Column(name = "reserved_stock")
    private Integer reservedStock = 0;

    @Column(name = "description")
    private String description;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at")
    private Long updatedAt;

    @Version
    @Column(nullable = false)
    private Integer version;

    /**
     * Kiểm tra sản phẩm có còn hàng không
     */
    public boolean hasStock(Integer requiredQuantity) {
        int available = stock - (reservedStock != null ? reservedStock : 0);
        return available >= requiredQuantity;
    }

    /**
     * Tính số hàng có sẵn
     */
    public Integer getAvailableStock() {
        return stock - (reservedStock != null ? reservedStock : 0);
    }
}
