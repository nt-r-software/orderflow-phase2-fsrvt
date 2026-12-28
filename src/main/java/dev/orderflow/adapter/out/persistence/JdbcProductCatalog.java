package dev.orderflow.adapter.out.persistence;

import dev.orderflow.application.port.ProductCatalog;
import dev.orderflow.domain.Money;
import dev.orderflow.domain.Product;
import dev.orderflow.domain.Sku;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcProductCatalog implements ProductCatalog {
    private static final String SELECT = "SELECT sku, name, color, size, price_cents FROM product";

    private final JdbcClient jdbc;

    JdbcProductCatalog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Product> all() {
        return jdbc.sql(SELECT + " ORDER BY sku").query(JdbcProductCatalog::product).list();
    }

    @Override
    public Optional<Product> find(Sku sku) {
        return jdbc.sql(SELECT + " WHERE sku = ?").param(sku.value()).query(JdbcProductCatalog::product).optional();
    }

    private static Product product(ResultSet rs, int row) throws SQLException {
        return new Product(new Sku(rs.getString(1)), rs.getString(2), rs.getString(3), rs.getString(4),
                new Money(rs.getInt(5)));
    }
}
