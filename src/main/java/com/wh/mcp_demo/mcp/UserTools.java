package com.wh.mcp_demo.mcp;

import java.util.List;

import com.wh.mcp_demo.entity.User;
import com.wh.mcp_demo.service.UserService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class UserTools {

    private final UserService users;

    public UserTools(UserService users) {
        this.users = users;
    }

    @Tool(name = "findUserById", description = "透過ID查找特定使用者")
    public User findById(@ToolParam(description = "被查詢的使用者ID") Long id) {
        return users.findById(id);
    }

    @Tool(name = "createUser", description = "新增使用者")
    public User create(@ToolParam(description = "被新增的使用者") UserInput user) {
        User entity = new User(user.name(), user.email(), user.phone());
        entity.setId(user.id());
        return users.save(entity);
    }

    @Tool(name = "deleteUser", description = "刪除使用者")
    public void deleteById(@ToolParam(description = "被刪除的使用者ID") Long id) {
        users.deleteById(id);
    }

    @Tool(name = "findAllUser", description = "找全部的員工")
    public List<User> findAll() {
        return users.findAll();
    }

    public record UserInput(
            @ToolParam(required = false) Long id,
            @ToolParam(required = false) String name,
            @ToolParam(required = false) String email,
            @ToolParam(required = false) String phone) {
    }
}
