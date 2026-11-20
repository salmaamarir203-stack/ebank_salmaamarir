package com.ma.customerservice;

import com.ma.customerservice.entities.Customer;
import com.ma.customerservice.service.CustomerService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;

import java.util.List;

@SpringBootApplication
public class CustomerServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(CustomerServiceApplication.class, args);
	}

	@Bean
	CommandLineRunner start(CustomerService service) {
		return args -> List.of("Mohammed", "Iman", "Yassine").forEach(name ->
				service.saveCustomer(Customer.builder()
						.name(name)
						.email(name.toLowerCase() + "@gmail.com")
						.build()));
	}

	@Bean
	ToolCallbackProvider customerTools(CustomerService service) {
		return MethodToolCallbackProvider.builder()
						.toolObjects(service)
						.build();
	}
}