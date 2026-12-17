package com.carsales.core.repository;

import com.carsales.core.model.UserAccount;

import java.util.List;

/**
 * 用户数据访问接口。实现由 MyBatis 的 XML 提供，业务层只调用这些方法。
 */
public interface UserRepository {
    /** 按登录名查账号，登录和“用户名不能重复”校验都会用到。 */
    UserAccount findByUsername(String username);
    /** 按主键查账号，令牌对应的用户编号最终会走到这里。 */
    UserAccount findById(Long id);
    /** 查询全部账号，按编号升序返回给用户管理页面。 */
    List<UserAccount> findAll();
    /** 插入新账号，执行成功后数据库生成的主键会写回 account.id。 */
    int insert(UserAccount account);
    /** 更新已有账号的密码密文、显示名称、角色和启用状态。 */
    int update(UserAccount account);
    /** 按主键删除账号。 */
    int deleteById(Long id);
    /** 统计仍然启用的管理员数量，防止把最后一个管理员停用或删除。 */
    long countEnabledAdmins();
}
