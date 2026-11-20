package com.ma.customerservice.web;

import com.ma.customerservice.entities.Customer;
import com.ma.customerservice.service.CustomerService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class CustomerRestController {

    private final CustomerService service;

    public CustomerRestController(CustomerService service) {
        this.service = service;
    }

    @GetMapping("/customers")
    public List<Customer> all() {
        return service.getAllCustomers();
    }

    @GetMapping("/customers/{id}")
    public Customer byId(@PathVariable Long id) {
        return service.findCustomerById(id);
    }

    @PostMapping("/customers")
    public Customer save(@RequestBody Customer customer) {
        return service.saveCustomer(customer);
    }
}