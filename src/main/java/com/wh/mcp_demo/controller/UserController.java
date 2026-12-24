package com.wh.mcp_demo.controller;

import com.wh.mcp_demo.entity.User;
import com.wh.mcp_demo.service.UserService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/user")
class UserController {

    private final UserService users;

    UserController(UserService users) {
        this.users = users;
    }

    @PostMapping
    User create(@RequestBody User user) {
        return users.save(user);
    }

    @GetMapping("/{id}")
    User get(@PathVariable Long id) {
        return users.findById(id);
    }

    @PutMapping("/{id}")
    User update(@PathVariable Long id, @RequestBody User user) {
        return users.update(id, user);
    }

    @DeleteMapping("/{id}")
    void delete(@PathVariable Long id) {
        users.deleteById(id);
    }
}
