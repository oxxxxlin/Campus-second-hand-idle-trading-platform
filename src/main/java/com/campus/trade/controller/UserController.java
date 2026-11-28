package com.campus.trade.controller;

import com.campus.trade.common.BusinessException;
import com.campus.trade.common.Constants;
import com.campus.trade.common.PageResult;
import com.campus.trade.dto.PasswordDTO;
import com.campus.trade.dto.ProfileDTO;
import com.campus.trade.entity.User;
import com.campus.trade.service.ItemService;
import com.campus.trade.service.OrderService;
import com.campus.trade.service.UserService;
import com.campus.trade.vo.ItemQuery;
import com.campus.trade.vo.ItemVO;
import com.campus.trade.vo.OrderVO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpSession;
import javax.validation.Valid;

/**
 * 个人中心：资料维护、密码修改、头像上传、我的发布、我的订单
 */
@Controller
@RequestMapping("/user")
public class UserController {

    private final UserService userService;
    private final ItemService itemService;
    private final OrderService orderService;

    public UserController(UserService userService, ItemService itemService, OrderService orderService) {
        this.userService = userService;
        this.itemService = itemService;
        this.orderService = orderService;
    }

    @GetMapping("/center")
    public String center(Model model) {
        User user = userService.currentUser();
        model.addAttribute("user", user);
        model.addAttribute("itemCount", itemService.countByUser(user.getId(), null));
        model.addAttribute("onSaleCount", itemService.countByUser(user.getId(), Constants.ITEM_ON_SALE));
        model.addAttribute("buyCount", orderService.countAsBuyer(user.getId(), null));
        model.addAttribute("sellCount", orderService.countAsSeller(user.getId(), null));
        // Redis 中的浏览记录与收藏，个人中心直接展示
        model.addAttribute("recentViewed", itemService.recentViewed(user.getId(), 6));
        model.addAttribute("favoriteItems", itemService.favoriteItems(user.getId()));
        if (!model.containsAttribute("profileForm")) {
            ProfileDTO dto = new ProfileDTO();
            dto.setNickname(user.getNickname());
            dto.setEmail(user.getEmail());
            dto.setPhone(user.getPhone());
            model.addAttribute("profileForm", dto);
        }
        if (!model.containsAttribute("passwordForm")) {
            model.addAttribute("passwordForm", new PasswordDTO());
        }
        return "user/center";
    }

    @PostMapping("/profile")
    public String updateProfile(@Valid @ModelAttribute("profileForm") ProfileDTO form,
                                BindingResult bindingResult, HttpSession session,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMsg",
                    bindingResult.getFieldError() == null ? "参数校验失败" : bindingResult.getFieldError().getDefaultMessage());
            return "redirect:/user/center";
        }
        User user = userService.currentUser();
        userService.updateProfile(user.getId(), form);
        refreshSession(session, user.getId());
        redirectAttributes.addFlashAttribute("msg", "个人资料已更新");
        return "redirect:/user/center";
    }

    @PostMapping("/password")
    public String changePassword(@Valid @ModelAttribute("passwordForm") PasswordDTO form,
                                 BindingResult bindingResult, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMsg",
                    bindingResult.getFieldError() == null ? "参数校验失败" : bindingResult.getFieldError().getDefaultMessage());
            return "redirect:/user/center";
        }
        User user = userService.currentUser();
        try {
            userService.changePassword(user.getId(), form);
            redirectAttributes.addFlashAttribute("msg", "密码修改成功，请牢记新密码");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/user/center";
    }

    @PostMapping("/avatar")
    public String updateAvatar(@RequestParam("file") MultipartFile file, HttpSession session,
                               RedirectAttributes redirectAttributes) {
        User user = userService.currentUser();
        try {
            userService.updateAvatar(user.getId(), file);
            refreshSession(session, user.getId());
            redirectAttributes.addFlashAttribute("msg", "头像已更新");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/user/center";
    }

    /**
     * 我的发布
     */
    /**
     * 我的收藏（数据存 Redis，无需建表）
     */
    @GetMapping("/favorites")
    public String favorites(Model model) {
        User user = userService.currentUser();
        model.addAttribute("favoriteItems", itemService.favoriteItems(user.getId()));
        return "user/favorites";
    }

    /**
     * 最近浏览
     */
    @GetMapping("/history")
    public String history(Model model) {
        User user = userService.currentUser();
        model.addAttribute("recentViewed", itemService.recentViewed(user.getId(), 20));
        return "user/history";
    }

    @GetMapping("/items")
    public String myItems(ItemQuery query, Model model) {
        User user = userService.currentUser();
        query.setUserId(user.getId());
        query.setStatus(null);
        query.setPageSize(10);
        PageResult<ItemVO> page = itemService.pageItems(query);
        model.addAttribute("page", page);
        model.addAttribute("query", query);
        model.addAttribute("urlPrefix", "/user/items?");
        return "user/items";
    }

    /**
     * 我的订单：type=buy 我买到的，type=sell 我卖出的
     */
    @GetMapping("/orders")
    public String myOrders(@RequestParam(value = "type", defaultValue = "buy") String type,
                           @RequestParam(value = "status", required = false) Integer status,
                           @RequestParam(value = "page", defaultValue = "1") long pageNum,
                           Model model) {
        PageResult<OrderVO> page = orderService.myOrders(type, status, pageNum, 10);
        model.addAttribute("page", page);
        model.addAttribute("type", type);
        model.addAttribute("status", status);
        StringBuilder prefix = new StringBuilder("/user/orders?type=").append(type).append("&");
        if (status != null) {
            prefix.append("status=").append(status).append("&");
        }
        model.addAttribute("urlPrefix", prefix.toString());
        return "user/orders";
    }

    private void refreshSession(HttpSession session, Long userId) {
        User latest = userService.getById(userId);
        latest.setPassword(null);
        session.setAttribute(Constants.SESSION_USER, latest);
    }
}
