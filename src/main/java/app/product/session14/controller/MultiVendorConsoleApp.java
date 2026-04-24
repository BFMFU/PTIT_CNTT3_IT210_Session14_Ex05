package app.product.session14.controller;

import app.product.session14.model.dto.CartItem;
import app.product.session14.model.dto.CheckoutResponse;
import app.product.session14.model.dto.ProductDTO;
import app.product.session14.model.entity.Order;
import app.product.session14.model.entity.Wallet;
import app.product.session14.service.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 🎯 MultiVendor Payment Console Application
 * 
 * Giao diện Console Menu để quản lý thanh toán đa bên
 * 
 * Menu Options:
 * 1. Nạp tiền vào ví
 * 2. Xem danh sách sản phẩm & kho
 * 3. Thêm sản phẩm vào giỏ hàng
 * 4. Xem giỏ hàng
 * 5. Thanh toán đơn hàng đa bên (Checkout)
 * 6. Xem số dư ví
 * 0. Thoát
 */
@Component
@Slf4j
public class MultiVendorConsoleApp {

    @Autowired
    private WalletService walletService;

    @Autowired
    private ProductService productService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private MultiVendorPaymentService paymentService;

    private Scanner scanner;
    private Long currentCustomerId = 1L;  // Mock: Customer ID = 1
    private List<CartItem> shoppingCart = new ArrayList<>();

    /**
     * ✅ Main Menu Loop
     */
    public void start() {
        scanner = new Scanner(System.in);
        boolean running = true;

        while (running) {
            printHeader("🛒 RIKKEI MALL - MULTI-VENDOR PAYMENT SYSTEM");
            System.out.println("\n┌─────────────────────────────────────────┐");
            System.out.println("│ MENU CHÍNH                              │");
            System.out.println("├─────────────────────────────────────────┤");
            System.out.println("│ 1. 💰 Nạp tiền vào ví                   │");
            System.out.println("│ 2. 📦 Xem danh sách sản phẩm & kho      │");
            System.out.println("│ 3. 🛍️  Thêm sản phẩm vào giỏ hàng        │");
            System.out.println("│ 4. 🛒 Xem giỏ hàng                      │");
            System.out.println("│ 5. 💳 Thanh toán đa bên                 │");
            System.out.println("│ 6. 👛 Xem số dư ví                      │");
            System.out.println("│ 0. 🚪 Thoát ứng dụng                    │");
            System.out.println("└─────────────────────────────────────────┘");
            System.out.print("\n➤ Chọn chức năng (0-6): ");

            try {
                int choice = readIntInput();

                switch (choice) {
                    case 1:
                        depositMoney();
                        break;
                    case 2:
                        viewProducts();
                        break;
                    case 3:
                        addToCart();
                        break;
                    case 4:
                        viewCart();
                        break;
                    case 5:
                        checkout();
                        break;
                    case 6:
                        viewWallet();
                        break;
                    case 0:
                        running = false;
                        System.out.println("\n✅ Cảm ơn bạn đã sử dụng Rikkei Mall. Tạm biệt!");
                        break;
                    default:
                        System.out.println("\n❌ Lựa chọn không hợp lệ. Vui lòng thử lại.");
                }

                System.out.println("\n" + "═".repeat(50));
                if (running) {
                    System.out.print("Nhấn Enter để tiếp tục...");
                    scanner.nextLine();
                }

            } catch (Exception e) {
                System.err.println("❌ Lỗi: " + e.getMessage());
                scanner.nextLine();  // Clear buffer
            }
        }

        scanner.close();
    }

    /**
     * ✅ Function 1: Nạp tiền vào ví
     */
    private void depositMoney() {
        printHeader("💰 NẠP TIỀN VÀO VÍ");

        try {
            System.out.print("➤ Nhập số tiền nạp (VND): ");
            Double amount = readDoubleInput();

            Wallet wallet = walletService.depositMoney(currentCustomerId, amount);

            printSuccess("Nạp tiền thành công!");
            System.out.println("├─ Số tiền nạp: " + formatCurrency(amount));
            System.out.println("├─ Số dư mới: " + formatCurrency(wallet.getBalance()));
            System.out.println("└─ Thời gian: " + formatTime(wallet.getUpdatedAt()));

        } catch (IllegalArgumentException e) {
            printError(e.getMessage());
        } catch (Exception e) {
            printError("Lỗi hệ thống: " + e.getMessage());
        }
    }

    /**
     * ✅ Function 2: Xem danh sách sản phẩm
     */
    private void viewProducts() {
        printHeader("📦 DANH SÁCH SẢN PHẨM CÓ HÀNG");

        try {
            List<ProductDTO> products = productService.getAvailableProducts();

            if (products.isEmpty()) {
                System.out.println("❌ Không có sản phẩm nào có hàng");
                return;
            }

            System.out.println("\n┌─────┬──────────────────────┬──────────────┬────────────┬──────────────┐");
            System.out.println("│ ID  │ Tên sản phẩm         │ Nhà cung cấp  │ Giá (VND)  │ Tồn kho      │");
            System.out.println("├─────┼──────────────────────┼──────────────┼────────────┼──────────────┤");

            for (ProductDTO product : products) {
                System.out.printf("│ %-3d │ %-20s │ %-12s │ %,10.0f │ %,12d │\n",
                        product.getId(),
                        truncate(product.getProductName(), 20),
                        truncate(product.getVendorName(), 12),
                        product.getPrice(),
                        product.getAvailableStock()
                );
            }

            System.out.println("└─────┴──────────────────────┴──────────────┴────────────┴──────────────┘");

        } catch (Exception e) {
            printError("Lỗi tải danh sách sản phẩm: " + e.getMessage());
        }
    }

    /**
     * ✅ Function 3: Thêm vào giỏ hàng
     */
    private void addToCart() {
        printHeader("🛍️  THÊM SẢN PHẨM VÀO GIỎ HÀNG");

        try {
            System.out.print("➤ Nhập ID sản phẩm: ");
            Long productId = readLongInput();

            var product = productService.getProduct(productId);

            System.out.print("➤ Nhập số lượng: ");
            Integer quantity = readIntInput();

            if (quantity <= 0) {
                printError("Số lượng phải > 0");
                return;
            }

            if (!product.hasStock(quantity)) {
                printError("Không đủ hàng. Tồn kho: " + product.getAvailableStock());
                return;
            }

            CartItem item = new CartItem(
                    productId,
                    product.getProductName(),
                    "Vendor",
                    product.getPrice(),
                    quantity
            );

            shoppingCart.add(item);
            printSuccess("Thêm vào giỏ hàng thành công!");
            System.out.println("├─ Sản phẩm: " + product.getProductName());
            System.out.println("├─ Số lượng: " + quantity);
            System.out.println("├─ Giá: " + formatCurrency(product.getPrice() * quantity));
            System.out.println("└─ Tổng items: " + shoppingCart.size());

        } catch (NumberFormatException e) {
            printError("Vui lòng nhập số hợp lệ");
        } catch (Exception e) {
            printError(e.getMessage());
        }
    }

    /**
     * ✅ Function 4: Xem giỏ hàng
     */
    private void viewCart() {
        printHeader("🛒 GIỎ HÀNG");

        if (shoppingCart.isEmpty()) {
            System.out.println("❌ Giỏ hàng trống");
            return;
        }

        System.out.println("\n┌─────┬──────────────────────┬────────────┬────────────┬──────────────┐");
        System.out.println("│ STT │ Tên sản phẩm         │ Số lượng    │ Giá (VND)  │ Thành tiền    │");
        System.out.println("├─────┼──────────────────────┼────────────┼────────────┼──────────────┤");

        Double totalAmount = 0.0;
        for (int i = 0; i < shoppingCart.size(); i++) {
            CartItem item = shoppingCart.get(i);
            Double subtotal = item.getSubtotal();
            totalAmount += subtotal;

            System.out.printf("│ %-3d │ %-20s │ %,10d │ %,10.0f │ %,12.0f │\n",
                    i + 1,
                    truncate(item.getProductName(), 20),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    subtotal
            );
        }

        System.out.println("├─────┴──────────────────────┴────────────┴────────────┼──────────────┤");
        System.out.printf("│                                                       │ %,12.0f │\n", totalAmount);
        System.out.println("└───────────────────────────────────────────────────────┴──────────────┘");
    }

    /**
     * ✅ Function 5: Thanh toán đa bên (🎯 MAIN CHECKOUT FLOW)
     */
    private void checkout() {
        printHeader("💳 THANH TOÁN ĐÃ BÊN");

        if (shoppingCart.isEmpty()) {
            printError("Giỏ hàng trống. Vui lòng thêm sản phẩm");
            return;
        }

        try {
            System.out.println("\n📋 Thông tin đơn hàng:");
            Double totalAmount = shoppingCart.stream()
                    .mapToDouble(CartItem::getSubtotal)
                    .sum();

            System.out.println("├─ Số sản phẩm: " + shoppingCart.size());
            System.out.println("├─ Tổng tiền: " + formatCurrency(totalAmount));

            Wallet wallet = walletService.getWallet(currentCustomerId);
            System.out.println("├─ Số dư ví: " + formatCurrency(wallet.getBalance()));
            System.out.println("└─ Có đủ tiền: " + (wallet.getBalance() >= totalAmount ? "✅ CÓ" : "❌ KHÔNG"));

            System.out.print("\n➤ Xác nhận thanh toán? (y/n): ");
            String confirm = scanner.nextLine().trim().toLowerCase();

            if (!confirm.equals("y")) {
                printError("Đã hủy thanh toán");
                return;
            }

            System.out.println("\n⏳ Đang tạo đơn hàng...");
            Order order = orderService.createOrder(currentCustomerId, shoppingCart);
            System.out.println("✅ Tạo đơn hàng thành công!");
            System.out.println("├─ Order ID: " + order.getId());
            System.out.println("└─ Order Number: " + order.getOrderNumber());

            System.out.println("\n⏳ Đang xử lý thanh toán...");
            CheckoutResponse response = paymentService.processMultiVendorPayment(currentCustomerId, order.getId());

            displayCheckoutResult(response);

            if (response.isSuccess()) {
                shoppingCart.clear();
            }

        } catch (Exception e) {
            printError("Lỗi checkout: " + e.getMessage());
        }
    }

    /**
     * ✅ Function 6: Xem số dư ví
     */
    private void viewWallet() {
        printHeader("👛 SỐ DƯ VÍ");

        try {
            Wallet wallet = walletService.getWallet(currentCustomerId);

            System.out.println("\n┌────────────────────────────────────┐");
            System.out.println("│ THÔNG TIN VÍ ĐIỆN TỬ              │");
            System.out.println("├────────────────────────────────────┤");
            System.out.printf("│ Customer ID:     %-18d │\n", currentCustomerId);
            System.out.printf("│ Số dư:           %18s │\n", formatCurrency(wallet.getBalance()));
            System.out.printf("│ Tiền tệ:         %-18s │\n", wallet.getCurrency());
            System.out.println("└────────────────────────────────────┘");

        } catch (Exception e) {
            printError("Lỗi: " + e.getMessage());
        }
    }

    /**
     * ✅ Display Checkout Result
     */
    private void displayCheckoutResult(CheckoutResponse response) {
        System.out.println("\n" + "═".repeat(60));

        if (response.isSuccess()) {
            System.out.println("🎉 THANH TOÁN THÀNH CÔNG! 🎉");
        } else if ("PARTIAL_FAILED".equals(response.getStatus())) {
            System.out.println("⚠️ THANH TOÁN MỘT PHẦN");
        } else {
            System.out.println("❌ THANH TOÁN THẤT BẠI ❌");
        }

        System.out.println("═".repeat(60));
        System.out.println("📋 Thông tin chi tiết:");
        System.out.println("├─ Order Number: " + response.getOrderNumber());
        System.out.println("├─ Tổng tiền: " + formatCurrency(response.getTotalAmount()));
        System.out.println("├─ Trạng thái: " + response.getStatus());
        System.out.println("├─ Thông báo: " + response.getMessage());

        if (response.getDetails() != null && !response.getDetails().isEmpty()) {
            System.out.println("└─ Chi tiết lỗi: " + response.getDetails());
        }

        System.out.println("═".repeat(60));
    }

    /**
     * ✅ Helper Methods
     */

    private void printHeader(String title) {
        System.out.println("\n" + "═".repeat(50));
        System.out.println("  " + title);
        System.out.println("═".repeat(50));
    }

    private void printSuccess(String message) {
        System.out.println("✅ " + message);
    }

    private void printError(String message) {
        System.out.println("❌ " + message);
    }

    private String formatCurrency(Double amount) {
        if (amount == null) return "0 VND";
        return String.format("%,d VND", amount.longValue());
    }

    private String formatTime(Long timestamp) {
        if (timestamp == null) return "N/A";
        return new Date(timestamp).toString();
    }

    private String truncate(String str, int length) {
        if (str.length() > length) {
            return str.substring(0, length - 3) + "...";
        }
        return String.format("%-" + length + "s", str);
    }

    private int readIntInput() {
        try {
            String input = scanner.nextLine().trim();
            return Integer.parseInt(input);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Vui lòng nhập số nguyên hợp lệ");
        }
    }

    private Long readLongInput() {
        try {
            String input = scanner.nextLine().trim();
            return Long.parseLong(input);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Vui lòng nhập số hợp lệ");
        }
    }

    private Double readDoubleInput() {
        try {
            String input = scanner.nextLine().trim();
            return Double.parseDouble(input);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Vui lòng nhập số hợp lệ");
        }
    }
}
