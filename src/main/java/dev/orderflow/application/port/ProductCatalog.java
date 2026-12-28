package dev.orderflow.application.port;

import dev.orderflow.domain.Product;
import dev.orderflow.domain.Sku;
import java.util.List;
import java.util.Optional;

public interface ProductCatalog {
    List<Product> all();

    Optional<Product> find(Sku sku);
}
