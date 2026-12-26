package com.payflow.wallet.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.payflow.wallet.dto.BalanceResponse;
import com.payflow.wallet.dto.TopUpRequest;
import com.payflow.wallet.dto.TransactionResponse;
import com.payflow.wallet.dto.TransferRequest;
import com.payflow.wallet.entity.Transaction;
import com.payflow.wallet.entity.TransactionType;
import com.payflow.wallet.entity.User;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.exception.BadRequestException;
import com.payflow.wallet.exception.InsufficientFundsException;
import com.payflow.wallet.exception.ResourceNotFoundException;
import com.payflow.wallet.repository.TransactionRepository;
import com.payflow.wallet.repository.WalletRepository;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private WalletService walletService;

    private Wallet walletWith(String email, String balance) {
        User user = new User();
        user.setName("Test User");
        user.setEmail(email);
        Wallet wallet = new Wallet();
        wallet.setId(1L);
        wallet.setUser(user);
        wallet.setBalance(new BigDecimal(balance));
        return wallet;
    }

    private Transaction existingTransaction(String key, Wallet source, Wallet target, String amount) {
        Transaction tx = new Transaction();
        tx.setId(42L);
        tx.setType(source == null ? TransactionType.TOP_UP : TransactionType.TRANSFER);
        tx.setAmount(new BigDecimal(amount));
        tx.setSourceWallet(source);
        tx.setTargetWallet(target);
        tx.setIdempotencyKey(key);
        return tx;
    }

    @Test
    void getBalanceReturnsCurrentBalance() {
        when(walletRepository.findByUserEmail("a@x.com"))
                .thenReturn(Optional.of(walletWith("a@x.com", "100.00")));

        BalanceResponse response = walletService.getBalance("a@x.com");

        assertEquals(new BigDecimal("100.00"), response.balance());
        assertEquals("a@x.com", response.email());
    }

    @Test
    void getBalanceThrowsWhenWalletMissing() {
        when(walletRepository.findByUserEmail("ghost@x.com")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> walletService.getBalance("ghost@x.com"));
    }

    @Test
    void topUpCreditsWalletAndPersistsTransaction() {
        Wallet wallet = walletWith("a@x.com", "50.00");
        when(transactionRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(walletRepository.findByUserEmailForUpdate("a@x.com")).thenReturn(Optional.of(wallet));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction tx = invocation.getArgument(0);
            tx.setId(7L);
            return tx;
        });

        TransactionResponse response = walletService.topUp("a@x.com",
                new TopUpRequest(new BigDecimal("25.00"), "key-1"));

        assertEquals(new BigDecimal("75.00"), wallet.getBalance());
        assertEquals("TOP_UP", response.type());
        assertEquals(new BigDecimal("25.00"), response.amount());
        assertEquals("a@x.com", response.targetEmail());
    }

    @Test
    void topUpIsIdempotentWhenKeyAlreadyUsed() {
        Wallet wallet = walletWith("a@x.com", "50.00");
        Transaction existing = existingTransaction("key-1", null, wallet, "25.00");
        when(transactionRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        TransactionResponse response = walletService.topUp("a@x.com",
                new TopUpRequest(new BigDecimal("25.00"), "key-1"));

        assertEquals(42L, response.id());
        verify(walletRepository, never()).findByUserEmailForUpdate(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transferMovesFundsBetweenWallets() {
        Wallet sender = walletWith("a@x.com", "100.00");
        Wallet receiver = walletWith("b@x.com", "20.00");
        when(transactionRepository.findByIdempotencyKey("key-2")).thenReturn(Optional.empty());
        when(walletRepository.findByUserEmailForUpdate("a@x.com")).thenReturn(Optional.of(sender));
        when(walletRepository.findByUserEmailForUpdate("b@x.com")).thenReturn(Optional.of(receiver));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction tx = invocation.getArgument(0);
            tx.setId(9L);
            return tx;
        });

        TransactionResponse response = walletService.transfer("a@x.com",
                new TransferRequest("b@x.com", new BigDecimal("30.00"), "key-2"));

        assertEquals(new BigDecimal("70.00"), sender.getBalance());
        assertEquals(new BigDecimal("50.00"), receiver.getBalance());
        assertEquals("TRANSFER", response.type());
        assertEquals("a@x.com", response.sourceEmail());
        assertEquals("b@x.com", response.targetEmail());
    }

    @Test
    void transferRejectsInsufficientFunds() {
        Wallet sender = walletWith("a@x.com", "10.00");
        Wallet receiver = walletWith("b@x.com", "20.00");
        when(transactionRepository.findByIdempotencyKey("key-3")).thenReturn(Optional.empty());
        when(walletRepository.findByUserEmailForUpdate("a@x.com")).thenReturn(Optional.of(sender));
        when(walletRepository.findByUserEmailForUpdate("b@x.com")).thenReturn(Optional.of(receiver));

        assertThrows(InsufficientFundsException.class, () -> walletService.transfer("a@x.com",
                new TransferRequest("b@x.com", new BigDecimal("30.00"), "key-3")));

        assertEquals(new BigDecimal("10.00"), sender.getBalance());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transferRejectsSelfTransfer() {
        assertThrows(BadRequestException.class, () -> walletService.transfer("a@x.com",
                new TransferRequest("a@x.com", new BigDecimal("10.00"), "key-4")));

        verifyNoInteractions(walletRepository);
    }

    @Test
    void transferIsIdempotentWhenKeyAlreadyUsed() {
        Wallet sender = walletWith("a@x.com", "100.00");
        Wallet receiver = walletWith("b@x.com", "20.00");
        Transaction existing = existingTransaction("key-5", sender, receiver, "30.00");
        when(transactionRepository.findByIdempotencyKey("key-5")).thenReturn(Optional.of(existing));

        TransactionResponse response = walletService.transfer("a@x.com",
                new TransferRequest("b@x.com", new BigDecimal("30.00"), "key-5"));

        assertEquals(42L, response.id());
        assertEquals(new BigDecimal("100.00"), sender.getBalance());
        verify(walletRepository, never()).findByUserEmailForUpdate(any());
        verify(transactionRepository, never()).save(any());
    }
}
