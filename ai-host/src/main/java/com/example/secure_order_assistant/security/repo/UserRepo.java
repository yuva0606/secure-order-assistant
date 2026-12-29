package com.example.secure_order_assistant.security.repo;

import com.example.secure_order_assistant.user.domain.Role;
import com.example.secure_order_assistant.user.domain.User;
import org.springframework.stereotype.Repository;

import java.util.Arrays;

@Repository
public class UserRepo {
    User[] users = {
            new User("user101", 101L, Role.USER, "$2a$12$U53ZiWfq9.QLVro5uuIqweF0tPFGR.5wngtMxwHvlRITzaezpgI7e"),
            new User("user102", 102L, Role.USER, "$2a$12$U53ZiWfq9.QLVro5uuIqweF0tPFGR.5wngtMxwHvlRITzaezpgI7e")
    };

    public User findUserByUserName(String userName) {
        return Arrays.stream(users)
                .filter(user -> user.userName().equals(userName))
                .findFirst()
                .orElse(null);
    }
}
