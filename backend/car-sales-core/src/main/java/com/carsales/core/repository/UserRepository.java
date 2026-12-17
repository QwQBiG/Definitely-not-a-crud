package com.carsales.core.repository;

import com.carsales.core.model.UserAccount;

import java.util.List;

/**
 * 用户数据访问接口。实现由 MyBatis 的 XML 提供，业务层只调用这些方法。
 */
public interface UserRepository {
    UserAccount findByUsername(String username);
    UserAccount findById(Long id);
    List<UserAccount> findAll();
    int insert(UserAccount account);
    int update(UserAccount account);
    int deleteById(Long id);
    long countEnabledAdmins();
}

