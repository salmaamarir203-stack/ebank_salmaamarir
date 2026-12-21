package com.ma.ebankservice.repository;

import com.ma.ebankservice.entities.Operation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OperationRepository extends JpaRepository<Operation, String> {
    List<Operation> findByAccountIdOrderByCreatedAtDesc(String accountId);
}