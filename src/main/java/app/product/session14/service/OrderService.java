package app.product.session14.service;

import app.product.session14.model.dto.CartItem;
import app.product.session14.model.entity.Order;
import app.product.session14.model.entity.OrderDetail;
import app.product.session14.model.entity.Product;
import app.product.session14.repository.OrderDetailRepository;
import app.product.session14.repository.OrderRepository;
import app.product.session14.repository.ProductRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * OrderService - Quản lý đơn hàng
 * 
 * ✅ Nguyên tắc:
 * - @Transactional(propagation=REQUIRED): Sử dụng transaction hiện tại hoặc tạo mới
 * - Tất cả thay đổi nằm trong scope của transaction
 */
@Service
@Slf4j
public class OrderService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderDetailRepository orderDetailRepository;

    @Autowired
    private ProductRepository productRepository;

    /**
     * ✅ Tạo đơn hàng mới từ giỏ hàng
     * 
     * Flow:
     * 1. Create Order (PENDING status)
     * 2. FOR EACH item in cart:
     *    ├─ Group by vendor
     *    ├─ Create OrderDetail
     *    ├─ Reserve stock
     *    └─ Accumulate total amount
     * 3. COMMIT or ROLLBACK (all-or-nothing)
     */
    @Transactional(rollbackFor = Exception.class)
    public Order createOrder(Long customerId, List<CartItem> cartItems) {
        log.info("📝 Tạo đơn hàng: Customer={}, Items={}", customerId, cartItems.size());

        // ✅ Validate
        if (cartItems == null || cartItems.isEmpty()) {
            throw new IllegalArgumentException("Giỏ hàng trống");
        }

        // Generate order number
        String orderNumber = "ORD_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8);

        try {
            // Calculate total amount
            Double totalAmount = cartItems.stream()
                    .mapToDouble(CartItem::getSubtotal)
                    .sum();

            // Create main order
            Order order = new Order(customerId, orderNumber, totalAmount);
            order.setStatus("PENDING");
            Order savedOrder = orderRepository.save(order);

            log.info("📦 Đơn hàng chính tạo: Order ID={}, OrderNumber={}, Total={}", 
                    savedOrder.getId(), savedOrder.getOrderNumber(), savedOrder.getTotalAmount());

            // Create order details & reserve stock
            for (CartItem item : cartItems) {
                Product product = productRepository.findById(item.getProductId())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Sản phẩm không tồn tại: " + item.getProductId()
                        ));

                // Check stock
                if (!product.hasStock(item.getQuantity())) {
                    throw new IllegalArgumentException(
                            "Không đủ hàng: " + product.getProductName() + 
                            " (Có: " + product.getAvailableStock() + ", Cần: " + item.getQuantity() + ")"
                    );
                }

                // Create order detail
                OrderDetail detail = new OrderDetail(
                        savedOrder.getId(),
                        product.getVendorId(),
                        product.getId(),
                        item.getQuantity(),
                        item.getUnitPrice()
                );
                OrderDetail savedDetail = orderDetailRepository.save(detail);

                // Reserve stock
                product.setReservedStock((product.getReservedStock() != null ? product.getReservedStock() : 0) + item.getQuantity());
                productRepository.save(product);

                log.info("✅ Chi tiết đơn hàng: OrderDetail ID={}, Product={}, Qty={}", 
                        savedDetail.getId(), product.getProductName(), item.getQuantity());
            }

            log.info("✅ Tạo đơn hàng thành công: Order ID={}", savedOrder.getId());
            return savedOrder;

        } catch (Exception e) {
            log.error("❌ Lỗi tạo đơn hàng: {}", e.getMessage(), e);
            throw new RuntimeException("Tạo đơn hàng thất bại: " + e.getMessage());
        }
    }

    /**
     * ✅ Lấy chi tiết đơn hàng
     */
    @Transactional(readOnly = true)
    public List<OrderDetail> getOrderDetails(Long orderId) {
        return orderDetailRepository.findByOrderId(orderId);
    }

    /**
     * ✅ Update order status
     * 
     * ⚠️ IMPORTANT:
     * - Không @Transactional vì được gọi trong transaction scope lớn
     */
    public void updateOrderStatus(Long orderId, String newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Đơn hàng không tồn tại"));
        
        order.setStatus(newStatus);
        order.setUpdatedAt(System.currentTimeMillis());
        orderRepository.save(order);
        
        log.info("🔄 Cập nhật trạng thái: Order ID={}, Status={}", orderId, newStatus);
    }

    /**
     * ✅ Update order detail status
     * 
     * ⚠️ IMPORTANT:
     * - Không @Transactional
     */
    public void updateOrderDetailStatus(Long orderDetailId, String newStatus) {
        OrderDetail detail = orderDetailRepository.findById(orderDetailId)
                .orElseThrow(() -> new IllegalArgumentException("Chi tiết đơn hàng không tồn tại"));
        
        detail.setStatus(newStatus);
        detail.setUpdatedAt(System.currentTimeMillis());
        orderDetailRepository.save(detail);
        
        log.info("🔄 Cập nhật chi tiết: OrderDetail ID={}, Status={}", orderDetailId, newStatus);
    }

    /**
     * ✅ Cancel order & unreserve stock
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long orderId) {
        log.info("❌ Hủy đơn hàng: Order ID={}", orderId);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Đơn hàng không tồn tại"));

        try {
            // Get order details
            List<OrderDetail> details = getOrderDetails(orderId);

            // Unreserve stock
            for (OrderDetail detail : details) {
                Product product = productRepository.findById(detail.getProductId())
                        .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại"));

                Integer reserved = product.getReservedStock() != null ? product.getReservedStock() : 0;
                if (reserved >= detail.getQuantity()) {
                    product.setReservedStock(reserved - detail.getQuantity());
                    productRepository.save(product);
                }

                detail.setStatus("CANCELLED");
                orderDetailRepository.save(detail);
            }

            // Update order status
            order.setStatus("CANCELLED");
            order.setUpdatedAt(System.currentTimeMillis());
            orderRepository.save(order);

            log.info("✅ Hủy đơn hàng thành công: Order ID={}", orderId);

        } catch (Exception e) {
            log.error("❌ Lỗi hủy đơn hàng: {}", e.getMessage(), e);
            throw new RuntimeException("Hủy đơn hàng thất bại: " + e.getMessage());
        }
    }
}
