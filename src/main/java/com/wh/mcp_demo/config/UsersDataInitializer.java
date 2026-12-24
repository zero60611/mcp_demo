package com.wh.mcp_demo.config;

import java.util.List;

import com.wh.mcp_demo.entity.User;
import com.wh.mcp_demo.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
class UsersDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(UsersDataInitializer.class);

    private final UserRepository users;

    UsersDataInitializer(UserRepository users) {
        this.users = users;
    }

    @Override
    public void run(String... args) {
        List<User> examples = List.of(
                new User("大谷", "otani@example.com", "0939789001"),
                new User("翔平", "shohei@example.com", "0939789002"),
                new User("楊泰", "yangtai@example.com", "0939789003"),
                new User("糾察隊隊長", "captain@example.com", "0939789003"),
                new User("廖小羊", "lamb@example.com", "0939789003"),
                new User("迷你羊", "mini@example.com", "0939789003")
        );
        users.saveAll(examples);
        log.info("Initialized {} demo users", examples.size());
    }
}
