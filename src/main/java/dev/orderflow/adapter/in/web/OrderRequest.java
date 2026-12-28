package dev.orderflow.adapter.in.web;

import dev.orderflow.domain.Cart;
import dev.orderflow.domain.CustomerName;
import dev.orderflow.domain.Quantity;
import dev.orderflow.domain.Sku;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** HTTP request body. Validates shape and size at the edge; business rules live in the domain. */
record OrderRequest(
        @NotBlank @Size(max = 80) String customerName,
        @NotEmpty @Size(max = 20) List<@NotNull @Valid Line> lines) {

    record Line(@NotBlank @Size(max = 40) String sku, @Min(1) @Max(Quantity.MAX) int quantity) {
    }

    Cart toCart() {
        return Cart.of(new CustomerName(customerName), lines.stream()
                .map(line -> new Cart.Item(new Sku(line.sku()), new Quantity(line.quantity())))
                .toList());
    }
}
