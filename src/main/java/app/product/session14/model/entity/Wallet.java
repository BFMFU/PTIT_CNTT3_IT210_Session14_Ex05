package app.product.session14.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Wallet Entity - Ví điện tử của khách hàng
 * 
 * Mối quan hệ:
 * - Một Customer có một Wallet (1-to-1)
 */
@Entity
@Table(name = "wallets")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Wallet {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", unique = true, nullable = false)
    private Long customerId;

    @Column(name = "balance", nullable = false)
    private Double balance;

    @Column(name = "currency", nullable = false)
    private String currency = "VND";

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "updated_at")
    private Long updatedAt;

    @Version
    @Column(nullable = false)
    private Integer version;

    public Wallet(Long customerId, Double initialBalance) {
        this.customerId = customerId;
        this.balance = initialBalance;
        this.currency = "VND";
        this.createdAt = System.currentTimeMillis();
        this.version = 0;
    }

    /**
     * Kiểm tra ví có đủ tiền không
     */
    public boolean hasEnoughBalance(Double amount) {
        return balance >= amount;
    }

    /**
     * Trừ tiền từ ví (trong transaction)
     */
    public void deduct(Double amount) {
        if (!hasEnoughBalance(amount)) {
            throw new IllegalArgumentException("Không đủ tiền trong ví. Hiện tại: " + balance + ", Cần: " + amount);
        }
        balance -= amount;
        updatedAt = System.currentTimeMillis();
    }

    /**
     * Cộng tiền vào ví (hoàn tiền, nạp tiền)
     */
    public void deposit(Double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền nạp phải > 0");
        }
        balance += amount;
        updatedAt = System.currentTimeMillis();
    }
}
