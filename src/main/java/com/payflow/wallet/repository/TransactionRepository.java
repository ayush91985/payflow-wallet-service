package com.payflow.wallet.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.payflow.wallet.entity.Transaction;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByIdempotencyKey(String idempotencyKey);

    @Query("select t from Transaction t where t.sourceWallet.user.email = :email "
            + "or t.targetWallet.user.email = :email order by t.createdAt desc")
    List<Transaction> findHistoryByUserEmail(@Param("email") String email);
}
