package com.sonnesen.keycloak.userstorage;

public record ExternalUser(
    String id,
    String username,
    String email,
    boolean enabled
) {

}
