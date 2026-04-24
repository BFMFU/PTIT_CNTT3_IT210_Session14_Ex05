package app.product.session14.service;

import app.product.session14.model.dto.ProductDTO;
import app.product.session14.model.entity.Product;
import app.product.session14.repository.ProductRepository;
import app.product.session14.repository.VendorRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * ProductService - Quản lý sản phẩm & kiểm tra kho
 */
@Service
@Slf4j
public class ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private VendorRepository vendorRepository;

    /**
     * ✅ Lấy danh sách sản phẩm có hàng
     */
    @Transactional(readOnly = true)
    public List<ProductDTO> getAvailableProducts() {
        log.info("📦 Lấy danh sách sản phẩm có hàng");
        
        List<Product> products = productRepository.findAll().stream()
                .filter(p -> p.getAvailableStock() > 0)
                .collect(Collectors.toList());

        return products.stream()
                .map(p -> {
                    String vendorName = vendorRepository.findById(p.getVendorId())
                            .map(v -> v.getVendorName())
                            .orElse("Unknown Vendor");
                    return new ProductDTO(
                            p.getId(),
                            p.getProductName(),
                            vendorName,
                            p.getPrice(),
                            p.getAvailableStock(),
                            p.getSku()
                    );
                })
                .collect(Collectors.toList());
    }

    /**
     * ✅ Lấy chi tiết sản phẩm
     */
    @Transactional(readOnly = true)
    public Product getProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại. ID: " + productId));
    }

    /**
     * ✅ Kiểm tra sản phẩm có hàng không
     */
    @Transactional(readOnly = true)
    public boolean hasStock(Long productId, Integer quantity) {
        Product product = getProduct(productId);
        return product.hasStock(quantity);
    }

    /**
     * ✅ Lấy số hàng có sẵn
     */
    @Transactional(readOnly = true)
    public Integer getAvailableStock(Long productId) {
        Product product = getProduct(productId);
        return product.getAvailableStock();
    }

    /**
     * ✅ Dành trữ hàng (Reserve Stock)
     * 
     * ⚠️ IMPORTANT:
     * - Không @Transactional vì được gọi trong transaction scope lớn
     * - Caller quản lý transaction
     */
    public void reserveStock(Long productId, Integer quantity) {
        log.info("🔒 Dành trữ hàng: Product={}, Quantity={}", productId, quantity);

        Product product = getProduct(productId);

        if (!product.hasStock(quantity)) {
            throw new IllegalArgumentException(
                    "Không đủ hàng. Cần: " + quantity + 
                    ", Có sẵn: " + product.getAvailableStock()
            );
        }

        product.setReservedStock((product.getReservedStock() != null ? product.getReservedStock() : 0) + quantity);
        productRepository.save(product);
    }

    /**
     * ✅ Hoàn trả hàng (Unreserve)
     * 
     * ⚠️ IMPORTANT:
     * - Không @Transactional
     * - Gọi khi thanh toán thất bại
     */
    public void unreserveStock(Long productId, Integer quantity) {
        log.info("🔓 Hoàn trả hàng: Product={}, Quantity={}", productId, quantity);

        Product product = getProduct(productId);
        Integer reserved = product.getReservedStock() != null ? product.getReservedStock() : 0;

        if (reserved < quantity) {
            log.warn("⚠️ Reserved stock không đủ để hoàn trả. Product={}, Reserved={}, ToReturn={}", 
                    productId, reserved, quantity);
            return;  // Graceful handling
        }

        product.setReservedStock(reserved - quantity);
        productRepository.save(product);
    }

    /**
     * ✅ Giảm stock vĩnh viễn (Finalize Sale)
     * 
     * ⚠️ IMPORTANT:
     * - Không @Transactional
     * - Gọi khi thanh toán thành công
     * - Vừa giảm stock, vừa giảm reserved
     */
    public void finalizeStock(Long productId, Integer quantity) {
        log.info("✂️ Giảm stock vĩnh viễn: Product={}, Quantity={}", productId, quantity);

        Product product = getProduct(productId);
        Integer reserved = product.getReservedStock() != null ? product.getReservedStock() : 0;

        if (reserved < quantity) {
            log.warn("⚠️ Reserved stock không đủ. Product={}, Reserved={}, ToReduce={}", 
                    productId, reserved, quantity);
        }

        product.setStock(product.getStock() - quantity);
        product.setReservedStock(Math.max(0, reserved - quantity));
        productRepository.save(product);
    }
}
