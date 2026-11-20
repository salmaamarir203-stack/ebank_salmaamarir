package com.ma.ebankservice.web;

import com.ma.ebankservice.entities.BankAccount;
import com.ma.ebankservice.service.BankAccountService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class BankAccountRestController {

    private final BankAccountService service;

    public BankAccountRestController(BankAccountService service) {
        this.service = service;
    }

    @GetMapping("/accounts")
    public List<BankAccount> all() {
        return service.getAllBankAccounts();
    }

    @GetMapping("/accounts/{id}")
    public BankAccount byId(@PathVariable String id) {
        return service.getBankAccountById(id);
    }

    @GetMapping("/accounts/customer/{customerId}")
    public List<BankAccount> byCustomer(@PathVariable Long customerId) {
        return service.getAccountsByCustomerId(customerId);
    }

    @PostMapping("/accounts")
    public BankAccount save(@RequestBody BankAccount account) {
        return service.saveBankAccount(account);
    }
}