package app.product.session14.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * VendorAccount Entity - Tài khoản ngân hàng/ví để nhận tiền của Vendor
 * 
 * Mối quan hệ:
 * - Một Vendor có một VendorAccount (1-to-1)
 * - VendorAccount lưu trữ tài khoản nhận tiền
 */
@Entity
@Table(name = "vendor_accounts")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class VendorAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vendor_id", unique = true, nullable = false)
    private Long vendorId;

    @Column(name = "account_number", unique = true, nullable = false)
    private String accountNumber;

    @Column(name = "bank_name")
    private String bankName;

    @Column(name = "account_holder")
    private String accountHolder;

    @Column(name = "balance", nullable = false)
    private Double balance = 0.0;  // Tiền chưa rút của vendor

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at")
    private Long updatedAt;

    @Version
    @Column(nullable = false)
    private Integer version;
}
