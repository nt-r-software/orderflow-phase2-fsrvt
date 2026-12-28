package dev.orderflow.domain;

public record CustomerName(String value) {

    public CustomerName {
        value = value == null ? "" : value.strip();
        if (value.isEmpty() || value.length() > 80) {
            throw OrderException.invalid("A customer name has 1 to 80 characters");
        }
    }
}
