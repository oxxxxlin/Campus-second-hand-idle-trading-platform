package com.campus.trade.controller.admin;

import com.campus.trade.common.BusinessException;
import com.campus.trade.common.PageResult;
import com.campus.trade.entity.User;
import com.campus.trade.service.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 后台用户管理：查询、启用/禁用、重置密码、角色调整
 */
@Controller
@RequestMapping("/admin/user")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/list")
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "status", required = false) Integer status,
                       @RequestParam(value = "page", defaultValue = "1") long pageNum,
                       Model model) {
        PageResult<User> page = userService.pageUsers(keyword, status, pageNum, 10);
        model.addAttribute("page", page);
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        StringBuilder prefix = new StringBuilder("/admin/user/list?");
        if (keyword != null && !keyword.trim().isEmpty()) {
            prefix.append("keyword=").append(keyword.trim()).append("&");
        }
        if (status != null) {
            prefix.append("status=").append(status).append("&");
        }
        model.addAttribute("urlPrefix", prefix.toString());
        return "admin/user/list";
    }

    @PostMapping("/toggle/{id}")
    public String toggle(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        try {
            User current = userService.currentUser();
            userService.toggleStatus(id, current.getId());
            redirectAttributes.addFlashAttribute("msg", "用户状态已更新");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/user/list";
    }

    @PostMapping("/reset/{id}")
    public String reset(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        try {
            userService.resetPassword(id);
            redirectAttributes.addFlashAttribute("msg", "密码已重置为 123456");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/user/list";
    }

    @PostMapping("/role/{id}")
    public String changeRole(@PathVariable("id") Long id,
                             @RequestParam("role") String role,
                             RedirectAttributes redirectAttributes) {
        try {
            userService.changeRole(id, role);
            redirectAttributes.addFlashAttribute("msg", "用户角色已更新为 " + role);
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/user/list";
    }
}
