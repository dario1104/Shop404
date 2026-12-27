package com.shop404.cartorders.service;

import com.shop404.cartorders.entity.User;
import com.shop404.cartorders.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Fornisce l'utente corrente dell'applicazione. Attualmente esiste un solo utente logico
 * senza login (id configurato); in futuro sarà risolto tramite autenticazione o sessione,
 * sostituendo questa implementazione senza toccare i casi d'uso.
 */
@Component
public class CurrentUserProvider {
    private final UserRepository users;
    private final long userId;

    public CurrentUserProvider(UserRepository users, @Value("${shop404.user.id:1}") long userId) {
        this.users = users;
        this.userId = userId;
    }

    public long currentUserId() {
        return userId;
    }

    public User currentUser() {
        return users.getReferenceById(userId);
    }
}
