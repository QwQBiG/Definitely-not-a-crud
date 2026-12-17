package com.carsales.boot.controller;

import com.carsales.boot.security.AuthInterceptor;
import com.carsales.boot.security.RequireRole;
import com.carsales.core.dto.CreateUserRequest;
import com.carsales.core.dto.UpdateUserRequest;
import com.carsales.core.dto.UserView;
import com.carsales.core.enums.UserRole;
import com.carsales.core.service.UserService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** 用户管理接口，整个类只有管理员角色能访问。 */
@RestController
@RequestMapping("/api/users")
@RequireRole(UserRole.ADMIN)
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    /** 管理员查看全部用户，返回内容不包含密码密文。 */
    public List<UserView> list() {
        return userService.listUsers();
    }

    @PostMapping
    /** 管理员创建一个新账号，密码在业务层加密后入库。 */
    public UserView create(@RequestBody CreateUserRequest request) {
        return userService.createUser(request);
    }

    @PutMapping("/{id}")
    /** 管理员修改指定用户；operatorId 是当前操作人，用来阻止停用或降级自己。 */
    public UserView update(@PathVariable Long id, @RequestBody UpdateUserRequest request,
                           @RequestAttribute(AuthInterceptor.CURRENT_USER) UserView currentUser) {
        return userService.updateUser(id, request, currentUser.getId());
    }

    @DeleteMapping("/{id}")
    /** 管理员删除指定用户，当前登录账号由业务层保护不允许删除。 */
    public Map<String, String> delete(@PathVariable Long id,
                                      @RequestAttribute(AuthInterceptor.CURRENT_USER) UserView currentUser) {
        userService.deleteUser(id, currentUser.getId());
        return Collections.singletonMap("message", "用户已删除");
    }
}
