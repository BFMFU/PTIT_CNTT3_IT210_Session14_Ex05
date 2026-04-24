package app.product.session14.repository;

import app.product.session14.model.entity.VendorAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VendorAccountRepository extends JpaRepository<VendorAccount, Long> {
    Optional<VendorAccount> findByVendorId(Long vendorId);
}
