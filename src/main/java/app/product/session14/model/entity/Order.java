package app.product.session14.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Order Entity - Đơn hàng chính (có thể chứa sản phẩm từ nhiều Vendor)
 * 
 * Mối quan hệ:
 * - Một Order thuộc về một Customer
 * - Một Order có nhiều OrderDetail (một chi tiết cho mỗi Vendor)
 */
@Entity
@Table(name = "orders")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "order_number", unique = true, nullable = false)
    private String orderNumber;

    @Column(name = "status", nullable = false)
    private String status;  
    // PENDING: Chờ thanh toán
    // PROCESSING: Đang xử lý từng vendor
    // PAID: Thanh toán thành công (tất cả vendor)
    // PARTIAL_FAILED: Một số vendor thất bại
    // CANCELLED: Hủy đơn
    // COMPLETED: Hoàn tất

    @Column(name = "total_amount", nullable = false)
    private Double totalAmount;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at")
    private Long updatedAt;

    @Version
    @Column(nullable = false)
    private Integer version;

    public Order(Long customerId, String orderNumber, Double totalAmount) {
        this.customerId = customerId;
        this.orderNumber = orderNumber;
        this.totalAmount = totalAmount;
        this.status = "PENDING";
        this.createdAt = System.currentTimeMillis();
        this.version = 0;
    }
}
