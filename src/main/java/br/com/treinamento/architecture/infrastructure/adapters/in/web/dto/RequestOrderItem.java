package br.com.treinamento.architecture.infrastructure.adapters.in.web.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RequestOrderItem(
        @Schema(maxLength = 255, pattern = "\\S")
        @NotBlank(message = "SKU is required")
        @Size(max = 255, message = "SKU must not exceed 255 characters")
        String sku,
        @Schema(type = "integer", format = "int32", minimum = "1")
        @NotNull(message = "Quantity is required")
        @Positive(message = "Quantity must be greater than zero")
        Integer quantity,
        @NotNull(message = "Unit price is required")
        @Positive(message = "Unit price must be greater than zero")
        @DecimalMin(value = "0.01", message = "Unit price must be greater than zero")
        BigDecimal unitPrice) {

        public RequestOrderItem(
                String sku,
                Integer quantity,
                BigDecimal unitPrice) {
            this.sku = sku;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }
}
