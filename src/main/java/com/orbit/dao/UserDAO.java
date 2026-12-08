package com.orbit.dao;

import com.orbit.model.Role;
import com.orbit.model.User;

import java.util.List;
import java.util.Optional;

public interface UserDAO {
    User create(User user);
    Optional<User> findById(long id);
    Optional<User> findByUsername(String username);
    List<User> findAll();
    List<User> search(String keyword, Role roleFilter);
    void update(User user);
    void updatePassword(long userId, String passwordHash, boolean mustChangePassword);
    void setActive(long userId, boolean active);
    void delete(long id);
    int countAll();
    int countActiveAdmins();
}
