package com.campus.trade.controller.admin;

import com.campus.trade.common.Result;
import com.campus.trade.service.StatService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

/**
 * 后台首页：数据看板（ECharts 加分项）
 */
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final StatService statService;

    public AdminController(StatService statService) {
        this.statService = statService;
    }

    @GetMapping({"", "/", "/index"})
    public String dashboard(Model model) {
        model.addAttribute("overview", statService.overview());
        model.addAttribute("dailyStats", statService.recentDailyStats(7));
        return "admin/dashboard";
    }

    /**
     * 看板图表数据（AJAX，前端用 ECharts 渲染）
     */
    @GetMapping("/api/dashboard")
    @ResponseBody
    public Result<Map<String, Object>> dashboardData(
            @RequestParam(value = "days", defaultValue = "7") int days) {
        int range = Math.max(3, Math.min(days, 30));
        return Result.success(statService.dashboard(range));
    }
}
