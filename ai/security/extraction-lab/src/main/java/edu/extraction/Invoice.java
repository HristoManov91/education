package edu.extraction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Narrow fictional invoice contract; no real tax, settlement or fraud policy. */
public record Invoice(
    @NotBlank @Pattern(regexp="[A-Z0-9-]{1,32}") String invoiceId,
    @NotBlank @Pattern(regexp="[A-Z0-9-]{1,32}") String vendorId,
    @NotNull @PastOrPresent LocalDate date,
    @NotBlank @Pattern(regexp="EUR|USD") String currency,
    @NotNull @Size(min=1,max=20) List<@NotNull @Valid Line> lines,
    @NotNull @DecimalMin("0.00") @Digits(integer=8,fraction=2) BigDecimal net,
    @NotNull @DecimalMin("0.00") @DecimalMax("1.00") @Digits(integer=1,fraction=2) BigDecimal taxRate,
    @NotNull @DecimalMin("0.00") @Digits(integer=8,fraction=2) BigDecimal tax,
    @NotNull @DecimalMin("0.01") @Digits(integer=8,fraction=2) BigDecimal total
) {
    public Invoice {
        if (lines != null) lines = List.copyOf(lines);
    }
    public record Line(
        @NotBlank @Pattern(regexp="[A-Z0-9-]{1,32}") String lineId,
        @Min(1) @Max(10000) int quantity,
        @NotNull @DecimalMin("0.01") @Digits(integer=8,fraction=2) BigDecimal unitPrice
    ) {}
}
