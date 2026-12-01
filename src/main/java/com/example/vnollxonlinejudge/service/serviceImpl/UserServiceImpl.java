package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.model.base.RedisKeyType;
import com.example.vnollxonlinejudge.model.vo.user.UserVo;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.model.entity.UserSolvedProblem;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.UserMapper;
import com.example.vnollxonlinejudge.service.OssService;
import com.example.vnollxonlinejudge.service.PermissionService;
import com.example.vnollxonlinejudge.service.RedisService;
import com.example.vnollxonlinejudge.service.UserSolvedProblemService;
import com.example.vnollxonlinejudge.utils.JwtToken;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.example.vnollxonlinejudge.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.example.vnollxonlinejudge.utils.BCryptSalt.generateSalt;
import static com.example.vnollxonlinejudge.utils.BCryptSalt.hashPasswordWithSalt;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);
    // 常量定义
    private static final String IDENTITY_SUPER_ADMIN = "SUPER_ADMIN";
    private static final String IDENTITY_ADMIN = "ADMIN";
    private static final String IDENTITY_USER = "USER";
    private static final String IDENTITY_VIP = "VIP";

    // 错误消息常量
    private static final String ERROR_USER_NOT_EXIST = "用户不存在";
    private static final String ERROR_PASSWORD_WRONG = "密码错误，请重试";
    private static final String ERROR_VERIFY_CODE = "验证码错误";
    private static final String ERROR_EMAIL_EXISTS = "邮箱已存在";
    private static final String ERROR_NAME_EXISTS = "用户名已存在";
    private static final String ERROR_ORIGIN_PASSWORD_WRONG = "原密码不正确";
    /** 管理员创建用户时的初始密码；必须和普通注册一样存入 salt + bcrypt，不能依赖数据库默认明文。 */
    private static final String DEFAULT_USER_PASSWORD = "123456";
    private final UserSolvedProblemService userSolvedProblemService;
    private final RedisService redisService;
    private final OssService ossService;
    private final PermissionService permissionService;
    @Autowired
    public UserServiceImpl(UserSolvedProblemService userSolvedProblemService,
                           RedisService redisService,
                           OssService ossService,
                           PermissionService permissionService) {
        this.userSolvedProblemService = userSolvedProblemService;
        this.redisService = redisService;
        this.ossService = ossService;
        this.permissionService = permissionService;
    }

    public void validateUserExists(User user) {
        if (user == null) {
            throw new BusinessException(ERROR_USER_NOT_EXIST);
        }
    }


    //@DS("master")
    @Override
    public String login(String account, String password) {
        User user;
        if (account != null && account.contains("@")) {
            user = lambdaQuery().eq(User::getEmail, account).one();
        } else {
            user = lambdaQuery().eq(User::getName, account).one();
        }

        validateUserExists(user);

        if (!Objects.equals(hashPasswordWithSalt(password, user.getSalt()), user.getPassword())) {
            throw new BusinessException(ERROR_PASSWORD_WRONG);
        }
        user.setLastLoginTime(LocalDateTime.now());
        this.updateById(user);
        String token = JwtToken.generateToken(String.valueOf(user.getId()),user.getIdentity());
        String loginTokenKey = RedisKeyType.LOGIN_TOKEN.generateKey(user.getId());
        redisService.deleteKey(loginTokenKey);
        redisService.setKey(loginTokenKey, token, 86400L);
        return token;
    }

    //@DS("master")
    @Override
    @Transactional
    public void register(String name, String password, String email,String verifyCode) {
        String key = RedisKeyType.REGISTER.generateKey(email);

        if (!redisService.IsExists(key)|| !Objects.equals(redisService.getValueByKey(key), verifyCode)){
            throw new BusinessException(ERROR_VERIFY_CODE);
        }
        if (lambdaQuery().eq(User::getEmail, email).exists()) {
            throw new BusinessException(ERROR_EMAIL_EXISTS);
        }
        if (lambdaQuery().eq(User::getName, name).exists()) {
            throw new BusinessException(ERROR_NAME_EXISTS);
        }
        String salt=generateSalt();

        User user = User.builder()
                .name(name)
                .password(hashPasswordWithSalt(password, salt))
                .email(email)
                .salt(salt)
                .identity(IDENTITY_USER)
                .build();

        this.save(user);
        Long userId = user.getId();
        if (userId == null) {
            User savedUser = lambdaQuery().eq(User::getEmail, email).one();
            if (savedUser == null || savedUser.getId() == null) {
                throw new BusinessException("注册失败，未获取到用户ID");
            }
            userId = savedUser.getId();
        }
        permissionService.syncUserRoleByIdentity(userId, IDENTITY_USER, false);
    }

    @Override
    public void forgetPassword(String newPassword, String email, String verifyCode) {
        String key = RedisKeyType.FORGET.generateKey(email);
        if (!redisService.checkKeyValue(key,verifyCode)){
            throw new BusinessException(ERROR_VERIFY_CODE);
        }

        QueryWrapper<User> wrapper=new QueryWrapper<>();
        wrapper.eq("email",email);
        User user=this.baseMapper.selectOne(wrapper);
        user.setPassword(hashPasswordWithSalt(newPassword,user.getSalt()));
        this.updateById(user);
        redisService.deleteKey(key);
    }

    // @DS("slave")
    @Override
    public UserVo getUserById(Long id) {
        User user = getById(id);

        validateUserExists(user);

        return new UserVo(user);
    }

    @Override
    public User getUserByEmail(String email) {
        QueryWrapper<User> wrapper=new QueryWrapper<>();
        wrapper.eq("email",email);
        return this.baseMapper.selectOne(wrapper);
    }

    //@DS("slave")
    @Override
    public List<UserSolvedProblem> getSolveProblem(Long userId) {
        return userSolvedProblemService.getSolveProblem(userId);
    }

    //@DS("slave")
    @Override
    public List<UserVo> getAllUserByAdmin(int pageNum, int pageSize, String keyword, Long userId) {
        // 一次性获取用户信息，避免多次查询
        String identity= UserContextHolder.getCurrentUserIdentity();

        QueryWrapper<User> queryWrapper = new QueryWrapper<>();

        // 根据当前用户身份过滤可见用户
        if (IDENTITY_ADMIN.equals(identity)) {
            // 管理员只能看到普通用户和VIP用户
            queryWrapper.in("identity", IDENTITY_USER, "VIP");
        }

        // 关键字查询
        if (StringUtils.isNotBlank(keyword)) {
            queryWrapper.and(wq -> wq.like("name", keyword)
                    .or()
                    .like("email", keyword));
        }

        // 分页查询
        Page<User> page = new Page<>(pageNum, pageSize);
        return this.page(page, queryWrapper)
                .getRecords()
                .stream()
                .map(UserVo::new)  // 或者 user -> new UserResponse(user)
                .collect(Collectors.toList());
    }

    //@DS("master")
    @Override
    public void updatePassword(String old_password, String password, Long userId) {
        User user = getById(userId);
        validateUserExists(user);

        if(!Objects.equals(user.getPassword(), hashPasswordWithSalt(old_password, user.getSalt()))) {
            throw new BusinessException(ERROR_ORIGIN_PASSWORD_WRONG);
        }
        user.setPassword(hashPasswordWithSalt(password,user.getSalt()));
        updateById(user);
    }

    //@DS("master")
    @Override
    public UserVo updateUserInfo(
            MultipartFile avatar, String email, String name, String signature, Long userId,
            String option, String verifyCode
    ) {
        User current = getById(userId);
        if (current == null) {
            throw new BusinessException(ERROR_USER_NOT_EXIST);
        }
        if (option == null || option.isBlank()) {
            throw new BusinessException("缺少个人信息修改类型");
        }
        String action = option;
        if (!"name".equals(action) && !"email".equals(action) && !"avatar".equals(action)) {
            throw new BusinessException("不支持的个人信息修改类型");
        }

        String targetEmail = current.getEmail();
        if ("email".equals(action)) {
            if (email == null || email.isBlank()) {
                throw new BusinessException("邮箱不能为空");
            }
            targetEmail = email.trim();
            if (Objects.equals(targetEmail, current.getEmail())) {
                throw new BusinessException("新邮箱不能与当前邮箱相同");
            }
            String key = RedisKeyType.UPDATE.generateKey(targetEmail);
            if (!redisService.checkKeyValue(key, verifyCode)) {
                throw new BusinessException(ERROR_VERIFY_CODE);
            }
            if (lambdaQuery().eq(User::getEmail, targetEmail).ne(User::getId, userId).exists()) {
                throw new BusinessException(ERROR_EMAIL_EXISTS);
            }
            redisService.deleteKey(key);
        }

        String targetName = name == null || name.isBlank() ? current.getName() : name.trim();
        if (!Objects.equals(targetName, current.getName())
                && lambdaQuery().eq(User::getName, targetName).ne(User::getId, userId).exists()) {
            throw new BusinessException(ERROR_NAME_EXISTS);
        }

        User user = User.builder()
                .id(userId)
                .email(targetEmail)
                .name(targetName)
                .signature(signature != null ? signature : current.getSignature())
                .build();
        if (avatar != null) {
            try {
                String fileUrl = ossService.uploadAvatar(avatar, userId);
                user.setAvatar(fileUrl);
            } catch (IOException e) {
                throw new BusinessException("上传头像失败，请联系管理员");
            }
        }
        updateById(user);
        return getUserById(userId);
    }
    //@DS("master")
    @Override
    public void updateSubmitCount(Long userId, int ok) {
        LambdaUpdateWrapper<User> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.setSql("submit_count = submit_count + 1") // 原子递增
                .setSql("pass_count = pass_count + " + ok)
                .eq(User::getId, userId);
        update(null, updateWrapper);
    }

    @Override
    public void deleteUserByAdmin(Long id,String currentIdentity) {
        User user=this.getById(id);
        validateUserExists(user);
        if (currentIdentity.equals(IDENTITY_SUPER_ADMIN)){
            if (user.getIdentity().equals(IDENTITY_SUPER_ADMIN))throw new BusinessException("无权限");
        }else if (currentIdentity.equals(IDENTITY_ADMIN)){
            if (!user.getIdentity().equals(IDENTITY_USER))throw new BusinessException("无权限");
        }
        this.baseMapper.deleteById(user);
    }

    @Override
    @Transactional
    public UserVo addUserByAdmin(String name, String email, String identity, String currentIdentity) {
        validateAdminTargetIdentity(currentIdentity, identity);
        if (lambdaQuery().eq(User::getEmail, email).exists()) {
            throw new BusinessException(ERROR_EMAIL_EXISTS);
        }

        if (lambdaQuery().eq(User::getName, name).exists()) {
            throw new BusinessException(ERROR_NAME_EXISTS);
        }

        // 之前依赖数据库默认值（password='123456'、salt=NULL），会导致该账号登录时
        // BCrypt.hashpw 收到 null salt 抛空指针；这里和注册流程一样生成 salt 并哈希。
        String salt = generateSalt();
        User user = User.builder()
                .name(name)
                .email(email)
                .identity(identity)
                .password(hashPasswordWithSalt(DEFAULT_USER_PASSWORD, salt))
                .salt(salt)
                .submitCount(0)
                .passCount(0)
                .build();

        save(user);
        Long userId = user.getId();
        if (userId == null) {
            User savedUser = lambdaQuery().eq(User::getEmail, email).one();
            if (savedUser == null || savedUser.getId() == null) {
                throw new BusinessException("创建用户失败，未获取到用户ID");
            }
            userId = savedUser.getId();
        }
        permissionService.syncUserRoleByIdentity(userId, identity, false);
        User savedUser = this.getById(userId);
        return new UserVo(savedUser);
    }

    @Override
    public UserVo updateUserInfoByAdmin(
            String email, String name,
            String identity, Long userId,String currentIdentity
    ) {
        User user=this.getById(userId);
        validateUserExists(user);
        if (currentIdentity.equals(IDENTITY_SUPER_ADMIN)){
            if (user.getIdentity().equals(IDENTITY_SUPER_ADMIN))throw new BusinessException("无权限");
        }else if (currentIdentity.equals(IDENTITY_ADMIN)){
            if (!user.getIdentity().equals(IDENTITY_USER))throw new BusinessException("无权限");
        }
        validateAdminTargetIdentity(currentIdentity, identity);
        if (lambdaQuery().eq(User::getEmail, email).ne(User::getId, userId).exists()) {
            throw new BusinessException(ERROR_EMAIL_EXISTS);
        }
        if (lambdaQuery().eq(User::getName, name).ne(User::getId, userId).exists()) {
            throw new BusinessException(ERROR_NAME_EXISTS);
        }

        user.setId(userId);
        user.setEmail(email);
        user.setName(name);
        user.setIdentity(identity);
        updateById(user);
        
        // 同步用户角色（根据身份分配对应角色，会自动使token失效）
        permissionService.syncUserRoleByIdentity(userId, identity, true);
        return new UserVo(this.getById(userId));
    }

    @Override
    public Long getCountByAdmin(String keyword, String identity) {
        if (identity == null) {
            throw new BusinessException("您无权限");
        }

        QueryWrapper<User> wrapper=new QueryWrapper<>();
        
        // 根据当前用户身份过滤可见用户
        if (IDENTITY_ADMIN.equals(identity)) {
            // 管理员只能看到普通用户和VIP用户
            wrapper.in("identity", IDENTITY_USER, "VIP");
        }

        if (StringUtils.isNotBlank(keyword)) {
            wrapper.and(wq -> wq.like("name", keyword)
                    .or()
                    .like("email", keyword));
        }
        return this.count(wrapper);
    }

    private void validateAdminTargetIdentity(String currentIdentity, String targetIdentity) {
        if (IDENTITY_SUPER_ADMIN.equals(currentIdentity)) {
            if (IDENTITY_SUPER_ADMIN.equals(targetIdentity)) {
                throw new BusinessException("无权限");
            }
            return;
        }
        if (IDENTITY_ADMIN.equals(currentIdentity)) {
            if (!IDENTITY_USER.equals(targetIdentity) && !IDENTITY_VIP.equals(targetIdentity)) {
                throw new BusinessException("无权限");
            }
            return;
        }
        throw new BusinessException("无权限");
    }

    @Override
    public Long getCount() {
        return this.count();
    }

    @Override
    public Map<String, Object> getAllUserPage(int pageNum, int pageSize) {
        QueryWrapper<User> wrapper = new QueryWrapper<>();
        wrapper.select("id", "name", "submit_count", "pass_count", "last_login_time", "avatar", "signature");
        wrapper.orderByDesc("pass_count").orderByAsc("submit_count").orderByAsc("name");

        Page<User> page = new Page<>(pageNum, pageSize);
        Page<User> result = this.page(page, wrapper);
        List<UserVo> records = result.getRecords()
                .stream()
                .map(UserVo::new)
                .collect(Collectors.toList());

        return Map.of(
                "records", records,
                "total", result.getTotal(),
                "pageNum", result.getCurrent(),
                "pageSize", result.getSize()
        );
    }

    @Override
    public List<Integer> getUserIdList(Long userId) {
        QueryWrapper<User> queryWrapper=new QueryWrapper<>();
        queryWrapper.select("id").ne("id",userId);
        return this.listObjs(queryWrapper);
    }

    @Override
    public List<User> getUsersByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return this.baseMapper.selectBatchIds(ids);
    }

    @Override
    public User getUserEntityById(Long id) {
        return this.baseMapper.selectById(id);
    }
}