package com.wh.mcp_demo.repository;

import com.wh.mcp_demo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
