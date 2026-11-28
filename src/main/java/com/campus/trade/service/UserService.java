package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.trade.common.BusinessException;
import com.campus.trade.common.Constants;
import com.campus.trade.common.PageResult;
import com.campus.trade.common.ResultCode;
import com.campus.trade.dto.PasswordDTO;
import com.campus.trade.dto.ProfileDTO;
import com.campus.trade.dto.RegisterDTO;
import com.campus.trade.entity.User;
import com.campus.trade.mapper.UserMapper;
import com.campus.trade.security.SecurityUtils;
import com.campus.trade.util.FileUploadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 用户业务：注册、登录信息、资料维护、后台用户管理
 */
@Slf4j
@Service
public class UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final FileUploadUtil fileUploadUtil;

    public UserService(UserMapper userMapper, PasswordEncoder passwordEncoder, FileUploadUtil fileUploadUtil) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.fileUploadUtil = fileUploadUtil;
    }

    /* ==================== 查询 ==================== */

    public User getByUsername(String username) {
        if (username == null) {
            return null;
        }
        return userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .last("limit 1"));
    }

    public User getById(Long id) {
        if (id == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXIST);
        }
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXIST);
        }
        return user;
    }

    /**
     * 当前登录用户（含完整字段，用于个人中心）
     */
    public User currentUser() {
        String username = SecurityUtils.requireUsername();
        User user = getByUsername(username);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    /**
     * 当前登录用户 ID
     */
    public Long currentUserId() {
        return currentUser().getId();
    }

    /* ==================== 注册与资料 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public User register(RegisterDTO dto) {
        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new BusinessException("两次输入的密码不一致");
        }
        if (getByUsername(dto.getUsername()) != null) {
            throw new BusinessException(ResultCode.USERNAME_EXIST);
        }
        User user = new User();
        user.setUsername(dto.getUsername());
        // 密码使用 BCrypt 加密，数据库中不存明文
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname());
        user.setEmail(dto.getEmail());
        user.setPhone(dto.getPhone());
        user.setAvatar("/images/avatar/default.svg");
        user.setRole(Constants.ROLE_USER);
        user.setStatus(Constants.USER_ENABLED);
        user.setSoldCount(0);
        user.setCreditScore(100);
        userMapper.insert(user);
        log.info("新用户注册成功：{}", user.getUsername());
        return user;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateProfile(Long userId, ProfileDTO dto) {
        User update = new User();
        update.setId(userId);
        update.setNickname(dto.getNickname());
        update.setEmail(dto.getEmail());
        update.setPhone(dto.getPhone());
        userMapper.updateById(update);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long userId, PasswordDTO dto) {
        if (!dto.getNewPassword().equals(dto.getConfirmPassword())) {
            throw new BusinessException("两次输入的新密码不一致");
        }
        User user = getById(userId);
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        if (dto.getOldPassword().equals(dto.getNewPassword())) {
            throw new BusinessException("新密码不能与原密码相同");
        }
        User update = new User();
        update.setId(userId);
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userMapper.updateById(update);
        log.info("用户 {} 修改了密码", user.getUsername());
    }

    @Transactional(rollbackFor = Exception.class)
    public String updateAvatar(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的头像");
        }
        String url = fileUploadUtil.upload(file, "avatar");
        User update = new User();
        update.setId(userId);
        update.setAvatar(url);
        userMapper.updateById(update);
        return url;
    }

    /* ==================== 后台管理 ==================== */

    public PageResult<User> pageUsers(String keyword, Integer status, long pageNum, long pageSize) {
        Page<User> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(User::getUsername, kw).or().like(User::getNickname, kw));
        }
        if (status != null) {
            wrapper.eq(User::getStatus, status);
        }
        wrapper.orderByDesc(User::getId);
        Page<User> result = userMapper.selectPage(page, wrapper);
        // 列表不返回密码
        List<User> records = result.getRecords();
        records.forEach(u -> u.setPassword(null));
        return PageResult.of(result);
    }

    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long userId, Long operatorId) {
        if (userId.equals(operatorId)) {
            throw new BusinessException("不能禁用当前登录的管理员账号");
        }
        User user = getById(userId);
        User update = new User();
        update.setId(userId);
        update.setStatus(user.getStatus() != null && user.getStatus() == Constants.USER_ENABLED
                ? Constants.USER_DISABLED : Constants.USER_ENABLED);
        userMapper.updateById(update);
        log.info("管理员 {} 将用户 {} 状态改为 {}", operatorId, userId, update.getStatus());
    }

    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long userId) {
        User update = new User();
        update.setId(userId);
        update.setPassword(passwordEncoder.encode("123456"));
        userMapper.updateById(update);
        log.info("管理员重置了用户 {} 的密码", userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeRole(Long userId, String role) {
        if (!Constants.ROLE_USER.equals(role) && !Constants.ROLE_SELLER.equals(role)
                && !Constants.ROLE_ADMIN.equals(role)) {
            throw new BusinessException("角色参数不合法");
        }
        User update = new User();
        update.setId(userId);
        update.setRole(role);
        userMapper.updateById(update);
    }

    /**
     * 交易完成后累加成交笔数；达到阈值自动升级为认证卖家（高阶：细粒度角色）
     */
    @Transactional(rollbackFor = Exception.class)
    public void increaseSoldCount(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return;
        }
        int sold = user.getSoldCount() == null ? 0 : user.getSoldCount();
        User update = new User();
        update.setId(userId);
        update.setSoldCount(sold + 1);
        if (sold + 1 >= Constants.SELLER_CERTIFY_ORDERS && Constants.ROLE_USER.equals(user.getRole())) {
            update.setRole(Constants.ROLE_SELLER);
            log.info("用户 {} 交易笔数达到 {}，自动升级为认证卖家", user.getUsername(), sold + 1);
        }
        userMapper.updateById(update);
    }
}
