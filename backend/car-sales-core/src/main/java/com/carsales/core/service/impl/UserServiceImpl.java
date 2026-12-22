package com.carsales.core.service.impl;

import com.carsales.core.dto.CreateUserRequest;
import com.carsales.core.dto.UpdateUserRequest;
import com.carsales.core.dto.UserView;
import com.carsales.core.enums.UserRole;
import com.carsales.core.exception.BusinessException;
import com.carsales.core.gateway.PasswordEncryptor;
import com.carsales.core.model.UserAccount;
import com.carsales.core.repository.UserRepository;
import com.carsales.core.service.UserService;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户管理业务实现。
 * 负责检查用户名、密码、角色，密码只保存加密后的密文。
 */
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final PasswordEncryptor passwordEncryptor;

    public UserServiceImpl(UserRepository userRepository, PasswordEncryptor passwordEncryptor) {
        this.userRepository = userRepository;
        this.passwordEncryptor = passwordEncryptor;
    }

    @Override
    /** 查询所有用户并逐个转成不含 passwordHash 的 UserView。 */
    public List<UserView> listUsers() {
        List<UserView> result = new ArrayList<>();
        for (UserAccount account : userRepository.findAll()) {
            result.add(AuthServiceImpl.toView(account));
        }
        return result;
    }

    @Override
    /** 创建用户：校验用户名格式、密码长度、显示名与角色，确认用户名不重复后 BCrypt 加密并插入，默认启用。 */
    public UserView createUser(CreateUserRequest request) {
        if (request == null) {
            throw new BusinessException("请填写用户信息");
        }
        String username = trim(request.getUsername());
        if (!username.matches("[A-Za-z0-9_]{3,20}")) {
            throw new BusinessException("用户名必须是 3～20 位字母、数字或下划线");
        }
        checkPassword(request.getPassword());
        String displayName = checkDisplayName(request.getDisplayName());
        if (request.getRole() == null) {
            throw new BusinessException("请选择用户角色");
        }
        if (userRepository.findByUsername(username) != null) {
            throw new BusinessException("用户名已存在");
        }
        UserAccount account = new UserAccount();
        account.setUsername(username);
        account.setPasswordHash(passwordEncryptor.encode(request.getPassword()));
        account.setDisplayName(displayName);
        account.setRole(request.getRole());
        account.setEnabled(true);
        userRepository.insert(account);
        return AuthServiceImpl.toView(account);
    }

    @Override
    /** 修改用户：取旧账号并校验显示名、角色、启用状态；阻止管理员停用/降级自己；可选校验并加密新密码后更新。 */
    public UserView updateUser(Long id, UpdateUserRequest request, Long operatorId) {
        UserAccount existing = requireUser(id);
        if (request == null) {
            throw new BusinessException("请填写要修改的信息");
        }
        String displayName = checkDisplayName(request.getDisplayName());
        UserRole role = request.getRole();
        if (role == null) {
            throw new BusinessException("请选择用户角色");
        }
        if (request.getEnabled() == null) {
            throw new BusinessException("请选择是否启用账号");
        }
        boolean enabled = request.getEnabled();
        // 管理员不能停用自己或把自己降级，避免把自己锁在系统外面。
        if (operatorId != null && operatorId.equals(id) && (!enabled || role != UserRole.ADMIN)) {
            throw new BusinessException("不能停用自己或修改自己的管理员角色");
        }
        existing.setDisplayName(displayName);
        existing.setRole(role);
        existing.setEnabled(enabled);
        if (request.getPassword() != null && !request.getPassword().trim().isEmpty()) {
            checkPassword(request.getPassword());
            existing.setPasswordHash(passwordEncryptor.encode(request.getPassword()));
        }
        userRepository.update(existing);
        return AuthServiceImpl.toView(requireUser(id));
    }

    @Override
    /** 删除用户：确认账号存在，禁止删除当前操作者，并保护系统中最后一个启用管理员，然后按主键删除。 */
    public void deleteUser(Long id, Long operatorId) {
        UserAccount existing = requireUser(id);
        if (operatorId != null && operatorId.equals(id)) {
            throw new BusinessException("不能删除当前登录的账号");
        }
        if (existing.getRole() == UserRole.ADMIN && Boolean.TRUE.equals(existing.getEnabled())
                && userRepository.countEnabledAdmins() <= 1) {
            throw new BusinessException("系统至少要保留一个可用的管理员");
        }
        userRepository.deleteById(id);
    }

    /** 按主键查询用户，不存在时抛出业务异常。 */
    private UserAccount requireUser(Long id) {
        UserAccount account = userRepository.findById(id);
        if (account == null) {
            throw new BusinessException("用户不存在");
        }
        return account;
    }

    /** 显示名称去掉首尾空格后要求非空且不超过 30 个字，返回整理后的名称。 */
    private String checkDisplayName(String value) {
        String name = trim(value);
        if (name.isEmpty() || name.length() > 30) {
            throw new BusinessException("显示名称不能为空，且不能超过 30 个字");
        }
        return name;
    }

    /** 密码不能为 null，长度必须在 6～50 位之间，不合法就抛 BusinessException。 */
    private void checkPassword(String password) {
        if (password == null || password.length() < 6 || password.length() > 50) {
            throw new BusinessException("密码长度必须在 6～50 位之间");
        }
    }

    /** 空引用当作空串，其余去掉首尾空格。 */
    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
