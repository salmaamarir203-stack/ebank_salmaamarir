package com.ma.ebankservice.service;

import com.ma.ebankservice.clients.CustomerRestClient;
import com.ma.ebankservice.entities.BankAccount;
import com.ma.ebankservice.model.Customer;
import com.ma.ebankservice.repository.BankAccountRepository;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class BankAccountService {

    private final BankAccountRepository repo;
    private final CustomerRestClient customerClient;

    public BankAccountService(BankAccountRepository repo, CustomerRestClient customerClient) {
        this.repo = repo;
        this.customerClient = customerClient;
    }

    @Tool(description = "Liste tous les comptes bancaires")
    public List<BankAccount> getAllBankAccounts() {
        List<BankAccount> accounts = repo.findAll();
        accounts.forEach(a -> a.setCustomer(customerClient.getCustomerById(a.getCustomerId())));
        return accounts;
    }

    @Tool(description = "Recherche un compte bancaire par son identifiant")
    public BankAccount getBankAccountById(@ToolParam(description = "Identifiant du compte") String id) {
        BankAccount account = repo.findById(id)
                .orElseThrow(() -> new RuntimeException("Account not found"));
        Customer customer = customerClient.getCustomerById(account.getCustomerId());
        account.setCustomer(customer);
        return account;
    }

    @Tool(description = "Liste les comptes bancaires d'un client")
    public List<BankAccount> getAccountsByCustomerId(@ToolParam(description = "Identifiant du client") Long customerId) {
        return repo.findByCustomerId(customerId);
    }

    @Tool(description = "Cree un nouveau compte bancaire")
    public BankAccount addBankAccount(
            @ToolParam(description = "Solde initial") double balance,
            @ToolParam(description = "Type du compte: CURRENT_ACCOUNT ou SAVING_ACCOUNT") String type,
            @ToolParam(description = "Identifiant du client") Long customerId) {
        BankAccount account = BankAccount.builder()
                .balance(balance)
                .type(type)
                .customerId(customerId)
                .build();
        return saveBankAccount(account);
    }

    public BankAccount saveBankAccount(BankAccount account) {
        try {
            customerClient.getCustomerById(account.getCustomerId());
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
        account.setId(UUID.randomUUID().toString());
        account.setCreatedAt(new Date());
        return repo.save(account);
    }
}
