package com.sonnesen.coretrade.customers.service;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

import com.sonnesen.coretrade.customers.domain.Customer;
import com.sonnesen.coretrade.customers.dto.CreateCustomerRequest;
import com.sonnesen.coretrade.customers.dto.CustomerResponse;
import com.sonnesen.coretrade.customers.dto.UpdateCustomerRequest;
import com.sonnesen.coretrade.customers.exception.CustomerNotFoundException;
import com.sonnesen.coretrade.customers.exception.DuplicateCustomerException;
import com.sonnesen.coretrade.customers.repository.CustomerRepository;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public CustomerResponse create(CreateCustomerRequest request) {
        if (customerRepository.existsByEmail(request.email())) {
            throw new DuplicateCustomerException("Email already in use: " + request.email());
        }

        Instant now = Instant.now();
        // id = null é proposital: é o que faz o Spring Data JDBC tratar isto como INSERT (não
        // UPDATE) e deixar o Postgres gerar o id via DEFAULT gen_random_uuid()::text.
        Customer newCustomer = new Customer(
                null,
                request.name(),
                request.email(),
                request.phone(),
                true,
                now,
                now);

        Customer saved = customerRepository.save(newCustomer);
        return CustomerResponse.from(saved);
    }

    public List<CustomerResponse> findAll() {
        return customerRepository.findAll().stream()
                .map(CustomerResponse::from)
                .toList();
    }

    public CustomerResponse findById(String id) {
        return CustomerResponse.from(getOrThrow(id));
    }

    public CustomerResponse update(String id, UpdateCustomerRequest request) {
        Customer existing = getOrThrow(id);

        Customer updated = new Customer(
                existing.id(),
                request.name(),
                request.email(),
                request.phone(),
                request.enabled(),
                existing.createdAt(),
                Instant.now()); // sem trigger de banco - updated_at é gerenciado aqui

        Customer saved = customerRepository.save(updated);
        return CustomerResponse.from(saved);
    }

    public void delete(String id) {
        Customer existing = getOrThrow(id);

        // Soft-disable, não DELETE físico: um cliente pode já ter pedidos associados no futuro
        // (order-service), então apagar a linha de verdade seria irreversível e sem trilha de
        // auditoria. Mesmo padrão usado no user-service pro campo "enabled".
        Customer disabled = new Customer(
                existing.id(),
                existing.name(),
                existing.email(),
                existing.phone(),
                false,
                existing.createdAt(),
                Instant.now());

        customerRepository.save(disabled);
    }

    private Customer getOrThrow(String id) {
        return customerRepository.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));
    }
}
