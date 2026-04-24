package app.product.session14.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OrderDetail Entity - Chi tiết đơn hàng cho từng Vendor
 * 
 * Mối quan hệ:
 * - Một Order có nhiều OrderDetail
 * - Một OrderDetail đại diện cho một sản phẩm từ một Vendor trong một đơn hàng
 * 
 * Ví dụ: 
 * Order #ORD001 có 2 chi tiết:
 *   - OrderDetail 1: iPhone từ VENDOR_A (Qty=1, Amount=1000)
 *   - OrderDetail 2: iPad từ VENDOR_B (Qty=2, Amount=1500)
 */
@Entity
@Table(name = "order_details")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderDetail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "vendor_id", nullable = false)
    private Long vendorId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", nullable = false)
    private Double unitPrice;

    @Column(name = "total_amount", nullable = false)
    private Double totalAmount;  // quantity * unitPrice

    @Column(name = "status", nullable = false)
    private String status;  
    // PENDING: Chờ xử lý
    // PROCESSING: Đang gọi payment cho vendor
    // PAID: Thanh toán thành công
    // FAILED: Thanh toán thất bại
    // CANCELLED: Hủy chi tiết này

    @Column(name = "vendor_payment_status")
    private String vendorPaymentStatus;  
    // NULL: Chưa thanh toán
    // SUCCESS: Đã chuyển tiền cho vendor
    // FAILED: Thất bại
    // REFUNDED: Hoàn tiền

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at")
    private Long updatedAt;

    @Version
    @Column(nullable = false)
    private Integer version;

    public OrderDetail(Long orderId, Long vendorId, Long productId, 
                       Integer quantity, Double unitPrice) {
        this.orderId = orderId;
        this.vendorId = vendorId;
        this.productId = productId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalAmount = quantity * unitPrice;
        this.status = "PENDING";
        this.createdAt = System.currentTimeMillis();
        this.version = 0;
    }
}
