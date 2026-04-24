package app.product.session14.service;

import app.product.session14.model.entity.Wallet;
import app.product.session14.repository.WalletRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * WalletService - Quản lý ví điện tử khách hàng
 * 
 * ✅ Nguyên tắc:
 * - @Transactional: REQUIRED (default) - Sử dụng transaction có sẵn hoặc tạo mới
 * - Tất cả method đều được wrapped trong transaction
 * - Mục đích: Tránh inconsistent state (nạp tiền thành công nhưng DB save fail)
 */
@Service
@Slf4j
public class WalletService {

    @Autowired
    private WalletRepository walletRepository;

    /**
     * ✅ Nạp tiền vào ví
     * 
     * Transaction Scope: 
     * - Propagation: REQUIRED
     * - Load wallet → Cộng tiền → Save → COMMIT/ROLLBACK
     * 
     * Input Validation:
     * - customerId not null
     * - amount > 0
     * - amount <= 100M (prevent overflow)
     */
    @Transactional(rollbackFor = Exception.class)
    public Wallet depositMoney(Long customerId, Double amount) {
        log.info("📥 Nạp tiền: Customer={}, Amount={}", customerId, amount);
        
        // ✅ Validate input
        if (customerId == null || customerId <= 0) {
            throw new IllegalArgumentException("Customer ID không hợp lệ");
        }
        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("Số tiền nạp phải > 0");
        }
        if (amount > 100_000_000) {
            throw new IllegalArgumentException("Số tiền nạp vượt quá giới hạn (100 triệu)");
        }

        try {
            Wallet wallet = walletRepository.findByCustomerId(customerId)
                    .orElseThrow(() -> new IllegalArgumentException("Ví không tồn tại. Customer: " + customerId));

            wallet.deposit(amount);
            Wallet saved = walletRepository.save(wallet);
            
            log.info("✅ Nạp tiền thành công: Wallet ID={}, New Balance={}", saved.getId(), saved.getBalance());
            return saved;

        } catch (Exception e) {
            log.error("❌ Lỗi nạp tiền: {}", e.getMessage(), e);
            throw new RuntimeException("Nạp tiền thất bại: " + e.getMessage());
        }
    }

    /**
     * ✅ Lấy thông tin ví (Không cần transaction vì chỉ read)
     * 
     * @Transactional(readOnly=true) giúp optimize:
     * - Spring sẽ không ghi changelog
     * - Database có thể optimize cho read-only query
     */
    @Transactional(readOnly = true)
    public Wallet getWallet(Long customerId) {
        return walletRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Ví không tồn tại. Customer: " + customerId));
    }

    /**
     * ✅ Kiểm tra số dư
     */
    @Transactional(readOnly = true)
    public Double getBalance(Long customerId) {
        Wallet wallet = getWallet(customerId);
        return wallet.getBalance();
    }

    /**
     * ✅ Trừ tiền từ ví (được gọi từ OrderService)
     * 
     * ⚠️ IMPORTANT:
     * - Không @Transactional ở đây vì caller sẽ quản lý transaction
     * - Caller sẽ gọi với @Transactional(propagation=Propagation.REQUIRED)
     * - Trừ tiền nằm trong scope của order transaction lớn
     * 
     * @param customerId Customer ID
     * @param amount Số tiền cần trừ
     * @return Ví sau khi trừ
     * @throws IllegalArgumentException Nếu không đủ tiền
     */
    public Wallet deductMoney(Long customerId, Double amount) {
        log.info("💸 Trừ tiền từ ví: Customer={}, Amount={}", customerId, amount);

        Wallet wallet = walletRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Ví không tồn tại"));

        if (!wallet.hasEnoughBalance(amount)) {
            throw new IllegalArgumentException(
                    "Không đủ tiền. Có: " + wallet.getBalance() + ", Cần: " + amount
            );
        }

        wallet.deduct(amount);
        return walletRepository.save(wallet);
    }

    /**
     * ✅ Hoàn tiền (Rollback khi thanh toán thất bại)
     * 
     * ⚠️ IMPORTANT:
     * - Không @Transactional vì được gọi trong transaction scope lớn
     */
    public Wallet refundMoney(Long customerId, Double amount) {
        log.info("🔄 Hoàn tiền: Customer={}, Amount={}", customerId, amount);

        Wallet wallet = walletRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Ví không tồn tại"));

        wallet.deposit(amount);
        return walletRepository.save(wallet);
    }
}
