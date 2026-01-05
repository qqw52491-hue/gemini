package com.medical.backend.service;

import com.medical.backend.entity.User;
import com.medical.backend.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class UserService {

    @Autowired
    private UserMapper userMapper;

    public User validateUser(String username, String password) {
        User user = userMapper.findByUsername(username);
        if (user != null && user.getPassword().equals(password)) {
            return user;
        }
        return null; // Invalid credentials
    }

    public boolean createUser(String username, String password, String role) {
        if (userMapper.findByUsername(username) != null) {
            return false; // User already exists
        }
        userMapper.insert(new User(username, password, role));
        return true;
    }

    public List<User> listUsers() {
        return userMapper.selectAll();
    }
}
