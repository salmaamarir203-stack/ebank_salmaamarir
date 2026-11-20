package com.ma.customerservice.service;

import com.ma.customerservice.entities.Customer;
import com.ma.customerservice.repository.CustomerRepository;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomerService {

    private final CustomerRepository repo;

    public CustomerService(CustomerRepository repo) {
        this.repo = repo;
    }

    @Tool(description = "Liste tous les clients bancaires")
    public List<Customer> getAllCustomers() {
        return repo.findAll();
    }

    @Tool(description = "Recherche un client bancaire par son identifiant")
    public Customer findCustomerById(@ToolParam(description = "Identifiant du client") Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new RuntimeException("Customer not found"));
    }

    @Tool(description = "Creer un nouveau client bancaire")
    public Customer createCustomer(@ToolParam(description = "Informations du client a creer") Customer customer) {
        return repo.save(customer);
    }

    public Customer saveCustomer(Customer customer) {
        return repo.save(customer);
    }
}