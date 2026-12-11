package com.sonnesen.coretrade.customers.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sonnesen.coretrade.customers.domain.Customer;
import com.sonnesen.coretrade.customers.dto.CreateCustomerRequest;
import com.sonnesen.coretrade.customers.dto.CustomerResponse;
import com.sonnesen.coretrade.customers.dto.UpdateCustomerRequest;
import com.sonnesen.coretrade.customers.exception.CustomerNotFoundException;
import com.sonnesen.coretrade.customers.exception.DuplicateCustomerException;
import com.sonnesen.coretrade.customers.repository.CustomerRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    private CustomerService customerService;

    private static final String EXISTING_ID = "abc-123";

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository);
    }

    @Test
    void create_deveSalvarComIdNulo() {
        CreateCustomerRequest request = new CreateCustomerRequest("Alice", "alice@example.com", "11999999999");
        when(customerRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer toSave = invocation.getArgument(0);
            return new Customer(
                    EXISTING_ID,
                    toSave.name(),
                    toSave.email(),
                    toSave.phone(),
                    toSave.enabled(),
                    toSave.createdAt(),
                    toSave.updatedAt());
        });

        CustomerResponse response = customerService.create(request);

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(captor.capture());
        Customer saved = captor.getValue();

        assertNull(saved.id(), "id deve ser null antes do save para o Spring Data JDBC tratar como INSERT");
        assertTrue(saved.enabled());
        assertEquals(EXISTING_ID, response.id());
        assertEquals("Alice", response.name());
    }

    @Test
    void create_deveLancarDuplicateCustomerException_quandoEmailJaExiste() {
        CreateCustomerRequest request = new CreateCustomerRequest("Alice", "alice@example.com", null);
        when(customerRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThrows(DuplicateCustomerException.class, () -> customerService.create(request));
        verify(customerRepository, never()).save(any());
    }

    @Test
    void findById_deveLancarCustomerNotFoundException_quandoIdInexistente() {
        when(customerRepository.findById("nao-existe")).thenReturn(Optional.empty());

        assertThrows(CustomerNotFoundException.class, () -> customerService.findById("nao-existe"));
    }

    @Test
    void update_deveLancarCustomerNotFoundException_quandoIdInexistente() {
        when(customerRepository.findById("nao-existe")).thenReturn(Optional.empty());

        assertThrows(
                CustomerNotFoundException.class,
                () -> customerService.update(
                        "nao-existe", new UpdateCustomerRequest("Bob", "bob@example.com", null, true)));
    }

    @Test
    void update_deveAtualizarCamposPreservandoIdECreatedAt() {
        Customer existing = new Customer(
                EXISTING_ID,
                "Alice",
                "old@example.com",
                "111",
                true,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
        when(customerRepository.findById(EXISTING_ID)).thenReturn(Optional.of(existing));
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CustomerResponse response = customerService.update(
                EXISTING_ID, new UpdateCustomerRequest("Alice Updated", "new@example.com", "222", false));

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(captor.capture());
        Customer saved = captor.getValue();

        assertEquals(EXISTING_ID, saved.id());
        assertEquals(existing.createdAt(), saved.createdAt()); // preservado
        assertEquals("Alice Updated", saved.name());
        assertEquals("new@example.com", saved.email());
        assertFalse(saved.enabled());
        assertTrue(saved.updatedAt().isAfter(existing.updatedAt()));
        assertFalse(response.enabled());
    }

    @Test
    void delete_deveLancarCustomerNotFoundException_quandoIdInexistente() {
        when(customerRepository.findById("nao-existe")).thenReturn(Optional.empty());

        assertThrows(CustomerNotFoundException.class, () -> customerService.delete("nao-existe"));
    }

    @Test
    void delete_deveDesabilitarCliente_semRemoverLinha() {
        Customer existing = new Customer(
                EXISTING_ID,
                "Alice",
                "alice@example.com",
                "111",
                true,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
        when(customerRepository.findById(EXISTING_ID)).thenReturn(Optional.of(existing));
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        customerService.delete(EXISTING_ID);

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(captor.capture());
        verify(customerRepository, never()).deleteById(any());
        assertFalse(captor.getValue().enabled());
        assertEquals(EXISTING_ID, captor.getValue().id());
    }
}
