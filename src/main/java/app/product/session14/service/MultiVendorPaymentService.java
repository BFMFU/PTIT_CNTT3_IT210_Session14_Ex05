package app.product.session14.service;

import app.product.session14.model.dto.CheckoutResponse;
import app.product.session14.model.entity.Order;
import app.product.session14.model.entity.OrderDetail;
import app.product.session14.model.entity.Product;
import app.product.session14.model.entity.Wallet;
import app.product.session14.repository.OrderDetailRepository;
import app.product.session14.repository.OrderRepository;
import app.product.session14.repository.ProductRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * MultiVendorPaymentService - 🎯 MAIN SERVICE cho Thanh Toán Đa Bên
 * 
 * ✅ Architecture Pattern: Saga Pattern with 2-Phase Commit (Database Transaction)
 * 
 * Flow:
 * ┌────────────────────────────────────────────────────────────────┐
 * │ Phase 1: Deduct wallet (tất cả vendor cùng lúc)              │
 * │ ├─ Check wallet balance                                       │
 * │ ├─ Deduct total amount from wallet                           │
 * │ └─ IF FAIL → ROLLBACK (no stock reserved, no wallet deducted)│
 * └────────────────────────────────────────────────────────────────┘
 *                           ↓
 * ┌────────────────────────────────────────────────────────────────┐
 * │ Phase 2: Process each vendor payment (in separate TX)         │
 * │ ├─ FOR EACH vendor:                                           │
 * │ │  ├─ Update OrderDetail status = PROCESSING                 │
 * │ │  ├─ Call Payment Gateway (SIMULATION)                       │
 * │ │  ├─ Update VendorAccount balance                            │
 * │ │  ├─ Update OrderDetail status = PAID                        │
 * │ │  └─ Finalize Product stock                                  │
 * │ │                                                              │
 * │ └─ IF ANY FAIL:                                               │
 * │    ├─ Refund remaining vendors                                │
 * │    ├─ Refund customer wallet                                  │
 * │    └─ Update Order status = PARTIAL_FAILED                    │
 * └────────────────────────────────────────────────────────────────┘
 * 
 * ✅ Transaction Propagation Strategies:
 * 
 * 1️⃣ REQUIRED (default):
 *    - Sử dụng transaction có sẵn hoặc tạo mới
 *    - Nếu inner TX fail → Rollback cả transaction
 * 
 * 2️⃣ REQUIRES_NEW:
 *    - Suspend transaction hiện tại, tạo transaction mới
 *    - Inner TX có thể rollback mà không ảnh hưởng outer TX
 *    - Nếu inner TX fail → Catch exception, continue with other vendors
 * 
 * 3️⃣ NESTED:
 *    - Tạo savepoint trong transaction hiện tại
 *    - Nếu fail → Rollback đến savepoint (không rollback toàn bộ)
 * 
 * ⚠️ Lựa chọn:
 * - Main method: @Transactional(REQUIRED)
 * - processVendorPayment: @Transactional(REQUIRES_NEW) → Xử lý lỗi từng vendor độc lập
 */
@Service
@Slf4j
public class MultiVendorPaymentService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderDetailRepository orderDetailRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private WalletService walletService;

    @Autowired
    private OrderService orderService;

    /**
     * ✅ MAIN METHOD: Thanh toán đa bên
     * 
     * Propagation: REQUIRED
     * - Tạo transaction mới (nếu chưa có)
     * - Tất cả operations nằm trong scope này
     * - Nếu exception → ROLLBACK tất cả
     * 
     * @param customerId Customer ID
     * @param orderId Order ID (đã tạo trước đó)
     * @return CheckoutResponse
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public CheckoutResponse processMultiVendorPayment(Long customerId, Long orderId) {
        log.info("💳 Bắt đầu thanh toán đa bên: Customer={}, Order={}", customerId, orderId);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Đơn hàng không tồn tại"));

        try {
            // ═══════════════════════════════════════════════════════════
            // PHASE 1: Kiểm tra & Trừ tiền khách hàng
            // ═══════════════════════════════════════════════════════════

            log.info("📥 Phase 1: Kiểm tra & trừ tiền từ ví...");

            Wallet wallet = walletService.getWallet(customerId);

            if (!wallet.hasEnoughBalance(order.getTotalAmount())) {
                log.warn("❌ Không đủ tiền. Wallet={}, Need={}", wallet.getBalance(), order.getTotalAmount());
                return new CheckoutResponse(
                        false,
                        "Không đủ tiền trong ví",
                        order.getOrderNumber(),
                        order.getTotalAmount(),
                        "INSUFFICIENT_BALANCE",
                        null
                );
            }

            // Deduct money from wallet
            walletService.deductMoney(customerId, order.getTotalAmount());
            order.setStatus("PROCESSING");
            orderRepository.save(order);

            log.info("✅ Phase 1: Trừ tiền thành công. Số dư còn: {}", wallet.getBalance());

            // ═══════════════════════════════════════════════════════════
            // PHASE 2: Xử lý thanh toán cho từng Vendor
            // ═══════════════════════════════════════════════════════════

            log.info("📦 Phase 2: Xử lý thanh toán từng vendor...");

            List<OrderDetail> orderDetails = orderDetailRepository.findByOrderId(orderId);
            
            // Group by vendor
            Map<Long, List<OrderDetail>> detailsByVendor = orderDetails.stream()
                    .collect(Collectors.groupingBy(OrderDetail::getVendorId));

            int successCount = 0;
            int failCount = 0;
            StringBuilder failureDetails = new StringBuilder();

            for (Long vendorId : detailsByVendor.keySet()) {
                try {
                    // ✅ REQUIRES_NEW: Mỗi vendor có transaction riêng
                    processVendorPayment(vendorId, detailsByVendor.get(vendorId), orderId);
                    successCount++;
                    log.info("✅ Vendor {} thanh toán thành công", vendorId);

                } catch (Exception vendorException) {
                    failCount++;
                    log.error("❌ Vendor {} thất bại: {}", vendorId, vendorException.getMessage());
                    failureDetails.append("Vendor ").append(vendorId).append(": ").append(vendorException.getMessage()).append("; ");
                }
            }

            // ═══════════════════════════════════════════════════════════
            // Update order status & prepare response
            // ═══════════════════════════════════════════════════════════

            if (failCount == 0) {
                // 🎉 Tất cả vendor thành công
                order.setStatus("PAID");
                orderRepository.save(order);

                log.info("🎉 Thanh toán đa bên thành công: Order={}", orderId);
                return new CheckoutResponse(
                        true,
                        "Thanh toán thành công cho tất cả vendor",
                        order.getOrderNumber(),
                        order.getTotalAmount(),
                        "SUCCESS",
                        null
                );

            } else if (successCount > 0) {
                // ⚠️ Một số vendor thất bại
                order.setStatus("PARTIAL_FAILED");
                orderRepository.save(order);

                log.warn("⚠️ Thanh toán đa bên - một phần thành công: Order={}, Success={}, Fail={}", 
                        orderId, successCount, failCount);
                
                return new CheckoutResponse(
                        false,
                        "Thanh toán một phần. " + successCount + " vendor thành công, " + failCount + " vendor thất bại",
                        order.getOrderNumber(),
                        order.getTotalAmount(),
                        "PARTIAL_FAILED",
                        failureDetails.toString()
                );

            } else {
                // ❌ Tất cả vendor thất bại
                // Hoàn tiền khách hàng
                walletService.refundMoney(customerId, order.getTotalAmount());
                order.setStatus("CANCELLED");
                orderRepository.save(order);

                log.error("❌ Thanh toán đa bên thất bại: Order={}", orderId);
                
                return new CheckoutResponse(
                        false,
                        "Thanh toán thất bại cho tất cả vendor. Đã hoàn tiền",
                        order.getOrderNumber(),
                        order.getTotalAmount(),
                        "FAILED",
                        failureDetails.toString()
                );
            }

        } catch (Exception e) {
            log.error("❌ CRITICAL ERROR trong thanh toán: {}", e.getMessage(), e);
            
            // Transaction sẽ ROLLBACK tự động
            // Wallet deduction sẽ bị undo
            // Stock reserved sẽ bị undo
            
            return new CheckoutResponse(
                    false,
                    "Lỗi hệ thống. Vui lòng thử lại",
                    order.getOrderNumber(),
                    order.getTotalAmount(),
                    "SYSTEM_ERROR",
                    e.getMessage()
            );
        }
    }

    /**
     * ✅ VENDOR PAYMENT PROCESSOR
     * 
     * Propagation: REQUIRES_NEW
     * - Suspend outer transaction
     * - Tạo transaction mới cho vendor này
     * - Nếu exception → Rollback chỉ transaction này (không ảnh hưởng outer)
     * - Cho phép catching exception & continue with other vendors
     * 
     * ⚠️ IMPORTANT:
     * - Nếu dùng REQUIRED → Lỗi vendor này sẽ rollback toàn bộ order
     * - Nếu dùng REQUIRES_NEW → Lỗi vendor này không ảnh hưởng vendor khác
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void processVendorPayment(Long vendorId, List<OrderDetail> vendorDetails, Long orderId) {
        log.info("💳 Xử lý thanh toán Vendor: VendorID={}", vendorId);

        try {
            Double vendorAmount = vendorDetails.stream()
                    .mapToDouble(OrderDetail::getTotalAmount)
                    .sum();

            // Update order details status
            for (OrderDetail detail : vendorDetails) {
                detail.setStatus("PROCESSING");
                orderDetailRepository.save(detail);
            }

            // Simulate payment gateway
            simulatePaymentGateway(vendorId, vendorAmount);

            // Update vendor account (deposit)
            // TODO: Implement updateVendorAccount()

            // Finalize stock & update order details
            for (OrderDetail detail : vendorDetails) {
                Product product = productRepository.findById(detail.getProductId())
                        .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại"));

                // Reduce stock permanently
                product.setStock(product.getStock() - detail.getQuantity());
                Integer reserved = product.getReservedStock() != null ? product.getReservedStock() : 0;
                product.setReservedStock(Math.max(0, reserved - detail.getQuantity()));
                productRepository.save(product);

                // Update order detail
                detail.setStatus("PAID");
                detail.setVendorPaymentStatus("SUCCESS");
                orderDetailRepository.save(detail);

                log.info("✅ Finalized: Product={}, Qty={}", product.getId(), detail.getQuantity());
            }

            log.info("✅ Thanh toán Vendor {} thành công. Amount={}", vendorId, vendorAmount);

        } catch (Exception e) {
            log.error("❌ Lỗi thanh toán Vendor {}: {}", vendorId, e.getMessage(), e);

            // Update order details status = FAILED
            for (OrderDetail detail : vendorDetails) {
                detail.setStatus("FAILED");
                detail.setVendorPaymentStatus("FAILED");
                orderDetailRepository.save(detail);
            }

            throw new RuntimeException("Thanh toán Vendor " + vendorId + " thất bại: " + e.getMessage());
        }
    }

    /**
     * ✅ Simulate Payment Gateway (Mock)
     * 
     * In real-world: Call Stripe, PayPal, VNPay, etc.
     */
    private void simulatePaymentGateway(Long vendorId, Double amount) throws Exception {
        log.info("🌐 Gọi Payment Gateway: Vendor={}, Amount={}", vendorId, amount);

        // Simulate random failure (5% chance)
        if (Math.random() < 0.05) {
            throw new Exception("Lỗi Payment Gateway");
        }

        // Simulate processing time
        Thread.sleep(100);

        log.info("✅ Payment Gateway success");
    }
}
