package com.payflow.wallet.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.payflow.wallet.dto.BalanceResponse;
import com.payflow.wallet.dto.TopUpRequest;
import com.payflow.wallet.dto.TransactionResponse;
import com.payflow.wallet.dto.TransferRequest;
import com.payflow.wallet.service.WalletService;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/wallet")
@Tag(name = "Wallet", description = "Balance, top-ups, transfers and history")
@SecurityRequirement(name = "bearerAuth")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/balance")
    public BalanceResponse balance(Authentication authentication) {
        return walletService.getBalance(authentication.getName());
    }

    @PostMapping("/topup")
    public TransactionResponse topUp(Authentication authentication,
            @Valid @RequestBody TopUpRequest request) {
        return walletService.topUp(authentication.getName(), request);
    }

    @PostMapping("/transfer")
    public TransactionResponse transfer(Authentication authentication,
            @Valid @RequestBody TransferRequest request) {
        return walletService.transfer(authentication.getName(), request);
    }

    @GetMapping("/transactions")
    public List<TransactionResponse> history(Authentication authentication) {
        return walletService.getHistory(authentication.getName());
    }
}
