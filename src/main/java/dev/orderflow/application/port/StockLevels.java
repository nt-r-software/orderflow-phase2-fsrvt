package dev.orderflow.application.port;

import dev.orderflow.domain.Sku;
import java.util.Map;

public interface StockLevels {
    Map<Sku, Integer> availability();
}
