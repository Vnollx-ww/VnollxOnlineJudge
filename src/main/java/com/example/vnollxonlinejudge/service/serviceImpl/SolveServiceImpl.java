package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.model.entity.Notification;
import com.example.vnollxonlinejudge.model.vo.solve.SolveVo;
import com.example.vnollxonlinejudge.model.entity.Solve;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.SolveMapper;
import com.example.vnollxonlinejudge.producer.NotificationProducer;
import com.example.vnollxonlinejudge.model.entity.Problem;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.service.NotificationService;
import com.example.vnollxonlinejudge.service.ProblemService;
import com.example.vnollxonlinejudge.service.SolveService;
import com.example.vnollxonlinejudge.service.UserService;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class SolveServiceImpl extends ServiceImpl<SolveMapper,Solve> implements SolveService {

    private final NotificationProducer notificationProducer;
    private final UserService userService;
    private final ProblemService problemService;


    @Autowired
    public SolveServiceImpl(NotificationProducer notificationProducer,
                            UserService userService,
                            ProblemService problemService){
        this.notificationProducer=notificationProducer;
        this.userService=userService;
        this.problemService=problemService;
    }

    @Override
    public void createSolve(String content, Long problemId, Long userId, String title) {
        User user = userService.getUserEntityById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        Problem problem = problemService.getProblemTitleRow(problemId);
        if (problem == null) {
            throw new BusinessException("题目不存在");
        }
        Solve solve=Solve.builder()
                .content(content)
                .name(user.getName())
                .problemId(problemId)
                .userId(userId)
                .title(title)
                .problemName(problem.getTitle())
                .status(0) // 0-待审核
                .createTime(DateTimeUtils.nowString())
                .build();

        this.save(solve);
    }

    @Override
    public SolveVo getSolve(Long id) {
        Solve solve = getById(id);
        if (solve == null) {
            throw new BusinessException("题解不存在");
        }
        return new SolveVo(solve);
    }


    @Override
    public List<SolveVo> getAllSolves(Long problemId){
        LambdaQueryWrapper<Solve> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Solve::getProblemId, problemId).eq(Solve::getStatus,true);
        return list(queryWrapper).stream()
                .map(SolveVo::new)
                .collect(Collectors.toList());
    }

    // 管理员功能实现
    @Override
    public List<SolveVo> getAllSolvesForAdmin(int page, int size, String keyword, Integer status) {
        LambdaQueryWrapper<Solve> queryWrapper = new LambdaQueryWrapper<>();
        
        // 关键词搜索
        if (StringUtils.hasText(keyword)) {
            queryWrapper.and(wrapper -> wrapper
                .like(Solve::getTitle, keyword)
                .or()
                .like(Solve::getProblemName, keyword)
                .or()
                .like(Solve::getName, keyword)
            );
        }
        
        // 状态筛选
        if (status != null) {
            queryWrapper.eq(Solve::getStatus, status);
        }
        
        // 按创建时间倒序
        queryWrapper.orderByDesc(Solve::getCreateTime);
        
        // 分页查询
        Page<Solve> solvePage = new Page<>(page + 1, size);
        Page<Solve> result = page(solvePage, queryWrapper);
        
        return result.getRecords().stream()
                .map(SolveVo::new)
                .collect(Collectors.toList());
    }

    @Override
    public SolveVo createSolveForAdmin(String content, String name, Long problemId, String title, String problemName) {
        Solve solve = Solve.builder()
                .content(content)
                .name(name)
                .problemId(problemId)
                .userId(0L) // 管理员创建，userId 设为 0
                .title(title)
                .problemName(problemName)
                .status(1) // 管理员创建直接通过
                .createTime(DateTimeUtils.nowString())
                .build();

        this.save(solve);
        return new SolveVo(solve);
    }

    @Override
    public SolveVo updateSolve(Long id, String content, String name, Long problemId, String title, String problemName) {
        Solve solve = getById(id);
        if (solve == null) {
            throw new BusinessException("题解不存在");
        }
        
        solve.setContent(content);
        solve.setName(name);
        solve.setProblemId(problemId);
        solve.setTitle(title);
        solve.setProblemName(problemName);
        
        this.updateById(solve);
        return new SolveVo(solve);
    }

    @Override
    @Transactional
    public SolveVo updateSolveStatus(Long id, Integer status) {
        Solve solve = getById(id);
        if (solve == null) {
            throw new BusinessException("题解不存在");
        }
        solve.setStatus(status);
        this.updateById(solve);
        String statusText = status == 1 ? "通过" : status == 2 ? "不通过" : "待审核";
        String description = String.format("你在题目 #%s《%s》中的题解【%s】审核%s",
                solve.getProblemId(),
                solve.getProblemName(),
                solve.getTitle(),
                statusText
        );
        Notification notification = Notification.builder()
                .title("审核结果通知")
                .description(description)
                .createTime(DateTimeUtils.nowString())
                .userId(solve.getUserId())
                .build();
        notificationProducer.sendNotification(notification);
        return new SolveVo(solve);
    }

    @Override
    public void deleteSolve(Long id) {
        Solve solve = getById(id);
        if (solve == null) {
            throw new BusinessException("题解不存在");
        }
        this.removeById(id);
    }

    @Override
    public Long getSolveCount(String keyword, Integer status) {
        LambdaQueryWrapper<Solve> queryWrapper = new LambdaQueryWrapper<>();
        
        // 关键词搜索
        if (StringUtils.hasText(keyword)) {
            queryWrapper.and(wrapper -> wrapper
                .like(Solve::getTitle, keyword)
                .or()
                .like(Solve::getProblemName, keyword)
                .or()
                .like(Solve::getName, keyword)
            );
        }
        
        // 状态筛选
        if (status != null) {
            queryWrapper.eq(Solve::getStatus, status);
        }
        
        return this.count(queryWrapper);
    }

}
