package com.example.identity_server.config;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final Map<String, AppUserDetails> users;

    public AppUserDetailsService(PasswordEncoder passwordEncoder) {

        this.users = Map.of(
                "user101", createUser(101L, "user101", "password101", passwordEncoder),
                "user102", createUser(102L, "user102", "password102", passwordEncoder),
                "user103", createUser(103L, "user103", "password103", passwordEncoder)
        );
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        AppUserDetails user = users.get(username);

        if (user == null) {
            throw new UsernameNotFoundException(username);
        }

        return user;
    }

    private AppUserDetails createUser(
            Long userId,
            String username,
            String password,
            PasswordEncoder passwordEncoder) {

        UserDetails delegate = User.withUsername(username)
                .password(passwordEncoder.encode(password))
                .roles("USER")
                .build();

        return new AppUserDetails(userId, delegate);
    }
}
