package com.wh.mcp_demo.service;

import java.util.List;
import java.util.NoSuchElementException;

import com.wh.mcp_demo.entity.User;
import com.wh.mcp_demo.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    public User findById(Long id) {
        return users.findById(id).orElseThrow(() -> new NoSuchElementException("User not found"));
    }

    public List<User> findAll() {
        return users.findAll();
    }

    @Transactional
    public User save(User user) {
        return users.save(user);
    }

    @Transactional
    public User update(Long id, User input) {
        User user = findById(id);
        user.setName(input.getName());
        user.setEmail(input.getEmail());
        return user;
    }

    @Transactional
    public void deleteById(Long id) {
        users.deleteById(id);
    }
}
