package com.payflow.wallet.dto;

import java.math.BigDecimal;

public record BalanceResponse(String email, BigDecimal balance) implements java.io.Serializable {
}
