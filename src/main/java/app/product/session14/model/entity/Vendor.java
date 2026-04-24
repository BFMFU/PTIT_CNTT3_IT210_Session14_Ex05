package app.product.session14.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Vendor Entity - Nhà cung cấp sản phẩm
 * 
 * Mối quan hệ:
 * - Một Vendor có nhiều Product
 * - Một Vendor có một VendorAccount (Tài khoản nhận tiền)
 */
@Entity
@Table(name = "vendors")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Vendor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vendor_name", nullable = false)
    private String vendorName;

    @Column(name = "vendor_code", unique = true, nullable = false)
    private String vendorCode;  // VD: VENDOR_001, VENDOR_002

    @Column(name = "contact_email", nullable = false)
    private String contactEmail;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "commission_rate", nullable = false)
    private Double commissionRate = 0.0;  // % hoa hồng

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at")
    private Long updatedAt;

    @Version
    @Column(nullable = false)
    private Integer version;
}
