package com.sonnesen.coretrade.users.service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.sonnesen.coretrade.users.domain.User;
import com.sonnesen.coretrade.users.dto.CreateUserRequest;
import com.sonnesen.coretrade.users.dto.UpdateUserRequest;
import com.sonnesen.coretrade.users.dto.UserResponse;
import com.sonnesen.coretrade.users.exception.DuplicateUserException;
import com.sonnesen.coretrade.users.exception.UserNotFoundException;
import com.sonnesen.coretrade.users.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse create(CreateUserRequest request) {
        // Sempre em minúsculas: o Keycloak passa o username em minúsculas para o SPI
        // (keycloak-user-storage), então "Alice" gravado com maiúscula nunca conseguiria logar.
        String username = normalize(request.username());
        String email = normalize(request.email());
        if (userRepository.existsByUsername(username)) {
            throw new DuplicateUserException("Username already in use: " + username);
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateUserException("Email already in use: " + email);
        }

        Instant now = Instant.now();
        // id = null é proposital: é o que faz o Spring Data JDBC tratar isto como INSERT (não
        // UPDATE) e deixar o Postgres gerar o id via DEFAULT gen_random_uuid()::text. Ver
        // javadoc de User para detalhes.
        User newUser = new User(
                null,
                username,
                email,
                passwordEncoder.encode(request.password()),
                true,
                now,
                now);

        User saved = userRepository.save(newUser);
        return UserResponse.from(saved);
    }

    public List<UserResponse> findAll() {
        return userRepository.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }

    public UserResponse findById(String id) {
        return UserResponse.from(getOrThrow(id));
    }

    public UserResponse update(String id, UpdateUserRequest request) {
        User existing = getOrThrow(id);

        User updated = new User(
                existing.id(),
                existing.username(),
                normalize(request.email()),
                existing.passwordHash(),
                request.enabled(),
                existing.createdAt(),
                Instant.now()); // sem trigger de banco - updated_at é gerenciado aqui

        User saved = userRepository.save(updated);
        return UserResponse.from(saved);
    }

    public void delete(String id) {
        User existing = getOrThrow(id);

        // Soft-disable, não DELETE físico: esta tabela também é lida pelo SPI de User Storage
        // do Keycloak (keycloak-user-storage), que já respeita a coluna "enabled" pra barrar
        // login. Um DELETE de verdade seria irreversível e sem trilha de auditoria.
        User disabled = new User(
                existing.id(),
                existing.username(),
                existing.email(),
                existing.passwordHash(),
                false,
                existing.createdAt(),
                Instant.now());

        userRepository.save(disabled);
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT);
    }

    private User getOrThrow(String id) {
        return userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
    }
}
