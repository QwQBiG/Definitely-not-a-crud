package com.carsales.core.service;

import com.carsales.core.dto.CreateUserRequest;
import com.carsales.core.dto.UpdateUserRequest;
import com.carsales.core.dto.UserView;

import java.util.List;

/** 用户管理的业务接口，只有管理员会调用。 */
public interface UserService {
    /** 查询全部用户，返回不含密码密文的 UserView。 */
    List<UserView> listUsers();
    /** 创建用户，检查用户名、密码、显示名称和角色。 */
    UserView createUser(CreateUserRequest request);
    /** 修改用户资料、角色、启用状态；可选重置密码；operatorId 用于阻止管理员锁死自己。 */
    UserView updateUser(Long id, UpdateUserRequest request, Long operatorId);
    /** 删除指定用户，当前登录账号不能删除。 */
    void deleteUser(Long id, Long operatorId);
}
