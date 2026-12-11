package com.sonnesen.coretrade.users.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sonnesen.coretrade.users.domain.User;
import com.sonnesen.coretrade.users.dto.CreateUserRequest;
import com.sonnesen.coretrade.users.dto.UpdateUserRequest;
import com.sonnesen.coretrade.users.dto.UserResponse;
import com.sonnesen.coretrade.users.exception.DuplicateUserException;
import com.sonnesen.coretrade.users.exception.UserNotFoundException;
import com.sonnesen.coretrade.users.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;

    private static final String EXISTING_ID = "abc-123";

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void create_deveSalvarComIdNuloEHashDaSenha() {
        CreateUserRequest request = new CreateUserRequest("alice", "alice@example.com", "Password123!");
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123!")).thenReturn("$2a$10$hashfake");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User toSave = invocation.getArgument(0);
            // Simula o que o Postgres faria: popula o id gerado pelo DEFAULT.
            return new User(
                    EXISTING_ID,
                    toSave.username(),
                    toSave.email(),
                    toSave.passwordHash(),
                    toSave.enabled(),
                    toSave.createdAt(),
                    toSave.updatedAt());
        });

        UserResponse response = userService.create(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertNull(saved.id(), "id deve ser null antes do save para o Spring Data JDBC tratar como INSERT");
        assertEquals("$2a$10$hashfake", saved.passwordHash());
        assertTrue(saved.enabled());
        assertEquals(EXISTING_ID, response.id());
        assertEquals("alice", response.username());
    }

    // O Keycloak passa o username em minúsculas para o SPI (que compara com =): um usuário gravado
    // como "Alice" nunca conseguiria logar. Username e e-mail são gravados sempre em minúsculas.
    @Test
    void create_deveGravarUsernameEEmailEmMinusculas() {
        CreateUserRequest request = new CreateUserRequest("Alice", "Alice@Example.COM", "Password123!");
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123!")).thenReturn("$2a$10$hashfake");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.create(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("alice", captor.getValue().username());
        assertEquals("alice@example.com", captor.getValue().email());
    }

    @Test
    void create_deveDetectarDuplicidade_mesmoComOutraCaixa() {
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThrows(
                DuplicateUserException.class,
                () -> userService.create(new CreateUserRequest("ALICE", "a@example.com", "Password123!")));
        verify(userRepository, never()).save(any());
    }

    @Test
    void update_deveGravarEmailEmMinusculas() {
        User existing = new User(
                EXISTING_ID,
                "alice",
                "old@example.com",
                "$2a$10$hashfake",
                true,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
        when(userRepository.findById(EXISTING_ID)).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.update(EXISTING_ID, new UpdateUserRequest("New@Example.COM", true));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("new@example.com", captor.getValue().email());
    }

    @Test
    void create_deveLancarDuplicateUserException_quandoUsernameJaExiste() {
        CreateUserRequest request = new CreateUserRequest("alice", "alice@example.com", "Password123!");
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThrows(DuplicateUserException.class, () -> userService.create(request));
        verify(userRepository, never()).save(any());
    }

    @Test
    void create_deveLancarDuplicateUserException_quandoEmailJaExiste() {
        CreateUserRequest request = new CreateUserRequest("alice", "alice@example.com", "Password123!");
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThrows(DuplicateUserException.class, () -> userService.create(request));
        verify(userRepository, never()).save(any());
    }

    @Test
    void findById_deveLancarUserNotFoundException_quandoIdInexistente() {
        when(userRepository.findById("nao-existe")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.findById("nao-existe"));
    }

    @Test
    void update_deveLancarUserNotFoundException_quandoIdInexistente() {
        when(userRepository.findById("nao-existe")).thenReturn(Optional.empty());

        assertThrows(
                UserNotFoundException.class,
                () -> userService.update("nao-existe", new UpdateUserRequest("x@example.com", true)));
    }

    @Test
    void update_devePreservarUsernameESenhaAtualizandoEmailEEnabled() {
        User existing = new User(
                EXISTING_ID,
                "alice",
                "old@example.com",
                "$2a$10$hashfake",
                true,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
        when(userRepository.findById(EXISTING_ID)).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.update(EXISTING_ID, new UpdateUserRequest("new@example.com", false));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertEquals(EXISTING_ID, saved.id());
        assertEquals("alice", saved.username()); // preservado
        assertEquals("$2a$10$hashfake", saved.passwordHash()); // preservado
        assertEquals("new@example.com", saved.email());
        assertFalse(saved.enabled());
        assertTrue(saved.updatedAt().isAfter(existing.updatedAt()));
        assertFalse(response.enabled());
    }

    @Test
    void delete_deveLancarUserNotFoundException_quandoIdInexistente() {
        when(userRepository.findById("nao-existe")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.delete("nao-existe"));
    }

    @Test
    void delete_deveDesabilitarUsuario_semRemoverLinha() {
        User existing = new User(
                EXISTING_ID,
                "alice",
                "alice@example.com",
                "$2a$10$hashfake",
                true,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
        when(userRepository.findById(EXISTING_ID)).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.delete(EXISTING_ID);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        verify(userRepository, never()).deleteById(any());
        assertFalse(captor.getValue().enabled());
        assertEquals(EXISTING_ID, captor.getValue().id());
    }
}
