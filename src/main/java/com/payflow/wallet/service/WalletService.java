package com.payflow.wallet.service;

import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.payflow.wallet.dto.BalanceResponse;
import com.payflow.wallet.dto.TopUpRequest;
import com.payflow.wallet.dto.TransactionResponse;
import com.payflow.wallet.dto.TransferRequest;
import com.payflow.wallet.entity.Transaction;
import com.payflow.wallet.entity.TransactionType;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.exception.BadRequestException;
import com.payflow.wallet.exception.InsufficientFundsException;
import com.payflow.wallet.exception.ResourceNotFoundException;
import com.payflow.wallet.repository.TransactionRepository;
import com.payflow.wallet.repository.WalletRepository;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;

    public WalletService(WalletRepository walletRepository, TransactionRepository transactionRepository) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
    }

    @Cacheable(value = "balances", key = "#email")
    @Transactional(readOnly = true)
    public BalanceResponse getBalance(String email) {
        Wallet wallet = walletRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for " + email));
        return new BalanceResponse(email, wallet.getBalance());
    }

    @Transactional
    @CacheEvict(value = "balances", key = "#email")
    public TransactionResponse topUp(String email, TopUpRequest request) {
        return transactionRepository.findByIdempotencyKey(request.idempotencyKey())
                .map(TransactionResponse::from)
                .orElseGet(() -> doTopUp(email, request));
    }

    private TransactionResponse doTopUp(String email, TopUpRequest request) {
        Wallet wallet = walletRepository.findByUserEmailForUpdate(email)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for " + email));
        wallet.setBalance(wallet.getBalance().add(request.amount()));

        Transaction transaction = new Transaction();
        transaction.setType(TransactionType.TOP_UP);
        transaction.setAmount(request.amount());
        transaction.setTargetWallet(wallet);
        transaction.setIdempotencyKey(request.idempotencyKey());
        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "balances", key = "#email"),
            @CacheEvict(value = "balances", key = "#request.toEmail()")
    })
    public TransactionResponse transfer(String email, TransferRequest request) {
        if (request.toEmail().equalsIgnoreCase(email)) {
            throw new BadRequestException("Cannot transfer to your own wallet");
        }
        return transactionRepository.findByIdempotencyKey(request.idempotencyKey())
                .map(TransactionResponse::from)
                .orElseGet(() -> doTransfer(email, request));
    }

    private TransactionResponse doTransfer(String email, TransferRequest request) {
        Wallet sender = walletRepository.findByUserEmailForUpdate(email)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for " + email));
        Wallet receiver = walletRepository.findByUserEmailForUpdate(request.toEmail())
                .orElseThrow(() -> new ResourceNotFoundException("No wallet found for recipient " + request.toEmail()));

        if (sender.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException("Insufficient balance: available "
                    + sender.getBalance() + ", requested " + request.amount());
        }

        sender.setBalance(sender.getBalance().subtract(request.amount()));
        receiver.setBalance(receiver.getBalance().add(request.amount()));

        Transaction transaction = new Transaction();
        transaction.setType(TransactionType.TRANSFER);
        transaction.setAmount(request.amount());
        transaction.setSourceWallet(sender);
        transaction.setTargetWallet(receiver);
        transaction.setIdempotencyKey(request.idempotencyKey());
        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getHistory(String email) {
        return transactionRepository.findHistoryByUserEmail(email).stream()
                .map(TransactionResponse::from)
                .toList();
    }
}
