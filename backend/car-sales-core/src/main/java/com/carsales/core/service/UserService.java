package com.carsales.core.service;

import com.carsales.core.dto.CreateUserRequest;
import com.carsales.core.dto.UpdateUserRequest;
import com.carsales.core.dto.UserView;

import java.util.List;

/** 用户管理的业务接口，只有管理员会调用。 */
public interface UserService {
    List<UserView> listUsers();
    UserView createUser(CreateUserRequest request);
    UserView updateUser(Long id, UpdateUserRequest request, Long operatorId);
    void deleteUser(Long id, Long operatorId);
}

