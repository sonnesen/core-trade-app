package com.sonnesen.coretrade.users.repository;

import java.util.Optional;

import org.springframework.data.repository.ListCrudRepository;

import com.sonnesen.coretrade.users.domain.User;

public interface UserRepository extends ListCrudRepository<User, String> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

}
