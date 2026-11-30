package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.model.dto.user.*;
import com.example.vnollxonlinejudge.model.entity.UserTag;
import com.example.vnollxonlinejudge.model.vo.user.UserVo;
import com.example.vnollxonlinejudge.model.entity.UserSolvedProblem;
import com.example.vnollxonlinejudge.model.vo.statistics.LearningAnalyticsVO;
import com.example.vnollxonlinejudge.service.OssService;
import com.example.vnollxonlinejudge.service.StatisticsService;
import com.example.vnollxonlinejudge.service.UserService;
import com.example.vnollxonlinejudge.service.UserTagService;
import com.example.vnollxonlinejudge.service.WsTicketService;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;
import com.example.vnollxonlinejudge.model.result.Result;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/v1/user")
public class UserController {
    private final UserService userService;
    private final UserTagService userTagService;
    private final StatisticsService statisticsService;
    private final OssService ossService;
    private final WsTicketService wsTicketService;

    @Autowired
    public UserController(UserService userService, UserTagService userTagService,
                          StatisticsService statisticsService, OssService ossService,
                          WsTicketService wsTicketService) {
        this.userService = userService;
        this.userTagService = userTagService;
        this.statisticsService = statisticsService;
        this.ossService = ossService;
        this.wsTicketService = wsTicketService;
    }

    @PostMapping("/ws-ticket")
    public Result<String> createWsTicket(@RequestParam(required = false) Long competitionId) {
        return Result.Success(
                wsTicketService.issue(UserContextHolder.getCurrentUserId(), competitionId),
                "签发 WebSocket 凭证成功");
    }
    @PostMapping("/login")
    public Result<String> login(@RequestBody LoginDTO request){
        String token = userService.login(request.getAccount(), request.getPassword());
        return Result.Success(token, "登录成功");
    }

    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterDTO request) {
        userService.register(
                request.getName(), request.getPassword(),
                request.getEmail(), request.getVerifyCode()
        );
        return Result.Success("注册成功");
    }
    @GetMapping("/profile")
    public Result<UserVo> getCurrentUser() {
        Long userId = UserContextHolder.getCurrentUserId();
        UserVo user = userService.getUserById(userId);
        return Result.Success(user, "获取用户信息成功");
    }
    @GetMapping("/{id}")
    public Result<UserVo> getUserById(@PathVariable Long id) {
        UserVo user = userService.getUserById(id);
        if (user != null && !Objects.equals(UserContextHolder.getCurrentUserId(), id)
                && !UserContextHolder.isAdmin()) {
            user.setEmail(null);
            user.setLastLoginTime(null);
        }
        return Result.Success(user, "获取用户信息成功");
    }
    @GetMapping("/solved-problems")
    public Result<List<UserSolvedProblem>> getSolveProblem(@RequestParam String userId){
        List<UserSolvedProblem> userSolvedProblems=userService.getSolveProblem(Long.parseLong(userId));
        return Result.Success(userSolvedProblems,"获取用户AC列表成功");
    }

    @PutMapping("/update/password")
    public Result<Void> updatePassword(@Valid @RequestBody UpdatePasswordDTO request) {
        Long userId = UserContextHolder.getCurrentUserId();
        userService.updatePassword(request.getOldPassword(), request.getNewPassword(), userId);
        return Result.Success("修改密码成功");
    }
    @PutMapping("/update/profile")
    public Result<UserVo> updateUserInfo(@Valid @ModelAttribute UpdateUserInfoDTO request) {
        Long userId = UserContextHolder.getCurrentUserId();
        UserVo user = userService.updateUserInfo(
                request.getAvatar(),request.getEmail(), request.getName(),
                request.getSignature(),userId, request.getOption(),
                request.getVerifyCode()
        );
        return Result.Success(user, "修改个人信息成功");
    }

    /** 上传图片（与头像同 bucket），prefix 默认 avatar，可按业务传入子目录前缀 */
    @PostMapping("/upload/avatar")
    public Result<String> uploadImage(@RequestParam("file") MultipartFile file,
                                     @RequestParam(value = "prefix", defaultValue = "avatar") String prefix) {
        if (file == null || file.isEmpty()) {
            return Result.LogicError("请选择文件");
        }
        try {
            String url = ossService.uploadImage(file, prefix);
            return Result.Success(url, "上传成功");
        } catch (Exception e) {
            return Result.SystemError("上传失败: " + e.getMessage());
        }
    }
    @GetMapping("/list")
    public Result<Map<String, Object>> getAllUser(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "30") int pageSize){
            return Result.Success(userService.getAllUserPage(pageNum, pageSize),"获取用户列表成功");
    }
    @GetMapping("/count")
    public Result<Long> getCount(){
        return Result.Success(userService.getCount(),"获取用户数量成功");
    }
    @PutMapping("/forget")
    public Result<Void> forgetPassword(@RequestBody ForgetPasswordDTO req){
        userService.forgetPassword(req.getNewPassword(),req.getEmail(),req.getVerifyCode());
        return Result.Success("修改密码成功");
    }
    @GetMapping("/my-progress")
    public Result<List<UserTag>> getUserTagPassStatusList() {
        Long userId = UserContextHolder.getCurrentUserId();
        return Result.Success(userTagService.getUserTagPassStatusList(userId));
    }

    /**
     * 用户学习数据统计（普通用户可访问，只能查看自己的数据）
     * @param days 近期天数，默认 30
     */
    @GetMapping("/learning-stats")
    public Result<LearningAnalyticsVO> getLearningStats(@RequestParam(defaultValue = "30") int days) {
        Long userId = UserContextHolder.getCurrentUserId();
        if (userId == null) {
            return Result.LogicError("请先登录");
        }
        if (days <= 0 || days > 365) {
            days = 30;
        }
        return Result.Success(statisticsService.getLearningAnalytics(userId, days), "获取成功");
    }
}
