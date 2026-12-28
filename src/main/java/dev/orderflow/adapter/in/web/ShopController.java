package dev.orderflow.adapter.in.web;

import dev.orderflow.application.model.Pipeline;
import dev.orderflow.application.PlaceOrder;
import dev.orderflow.application.ShopQueries;
import dev.orderflow.domain.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Translates HTTP to use cases and back. No rules, no SQL. */
@RestController
@RequestMapping("/api")
class ShopController {

    private final PlaceOrder placeOrder;
    private final ShopQueries queries;

    ShopController(PlaceOrder placeOrder, ShopQueries queries) {
        this.placeOrder = placeOrder;
        this.queries = queries;
    }

    @GetMapping("/products")
    List<Responses.CatalogItem> products() {
        return queries.catalogue().stream().map(Responses.CatalogItem::of).toList();
    }

    @PostMapping("/orders")
    ResponseEntity<Responses.OrderView> place(
            @RequestHeader("Idempotency-Key") @Pattern(regexp = IdempotencyKey.FORMAT) String key,
            @Valid @RequestBody OrderRequest request) {
        var placement = placeOrder.place(new IdempotencyKey(key), request.toCart());
        var response = placement.replayed()
                ? ResponseEntity.ok().header("Idempotent-Replay", "true")
                : ResponseEntity.created(URI.create("/api/orders/" + placement.order().id()));
        return response.body(Responses.OrderView.of(placement.order()));
    }

    @GetMapping("/orders")
    List<Responses.OrderView> recent() {
        return queries.recentOrders().stream().map(Responses.OrderView::of).toList();
    }

    @GetMapping("/orders/{id}")
    Responses.OrderView order(@PathVariable UUID id) {
        return Responses.OrderView.of(queries.order(id));
    }

    @GetMapping("/pipeline")
    Pipeline pipeline() {
        return queries.pipeline();
    }
}
