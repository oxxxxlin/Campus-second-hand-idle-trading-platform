package com.campus.trade.controller.admin;

import com.campus.trade.common.PageResult;
import com.campus.trade.service.OrderService;
import com.campus.trade.vo.OrderVO;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 后台订单管理：全平台订单查询
 */
@Controller
@RequestMapping("/admin/order")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/list")
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "status", required = false) Integer status,
                       @RequestParam(value = "page", defaultValue = "1") long pageNum,
                       Model model) {
        PageResult<OrderVO> page = orderService.pageOrders(null, null, status, keyword, pageNum, 10);
        model.addAttribute("page", page);
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        StringBuilder prefix = new StringBuilder("/admin/order/list?");
        if (keyword != null && !keyword.trim().isEmpty()) {
            prefix.append("keyword=").append(keyword.trim()).append("&");
        }
        if (status != null) {
            prefix.append("status=").append(status).append("&");
        }
        model.addAttribute("urlPrefix", prefix.toString());
        return "admin/order/list";
    }
}
