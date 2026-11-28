package com.campus.trade.controller;

import com.campus.trade.common.BusinessException;
import com.campus.trade.common.Constants;
import com.campus.trade.dto.OrderCreateDTO;
import com.campus.trade.entity.Orders;
import com.campus.trade.service.ItemService;
import com.campus.trade.service.OrderService;
import com.campus.trade.vo.ItemVO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 订单流程：确认下单 → 模拟支付 → 确认完成 / 取消
 *
 * <p>所有操作都校验操作人身份，防止水平越权；
 * 下单接口带一次性令牌，防止重复提交产生重复订单。</p>
 */
@Controller
@RequestMapping("/order")
public class OrderController {

    private final OrderService orderService;
    private final ItemService itemService;

    public OrderController(OrderService orderService, ItemService itemService) {
        this.orderService = orderService;
        this.itemService = itemService;
    }

    /**
     * 确认下单页：展示物品信息并生成一次性令牌
     */
    @GetMapping("/confirm/{itemId}")
    public String confirm(@PathVariable("itemId") Long itemId, Model model,
                          RedirectAttributes redirectAttributes) {
        ItemVO item = itemService.detail(itemId, false);
        if (item.getStatus() == null || item.getStatus() != Constants.ITEM_ON_SALE) {
            redirectAttributes.addFlashAttribute("errorMsg", "该物品已下架或已售出");
            return "redirect:/item/detail/" + itemId;
        }
        model.addAttribute("item", item);
        model.addAttribute("token", orderService.createOrderToken());
        return "order/confirm";
    }

    @PostMapping("/create")
    public String create(OrderCreateDTO form, RedirectAttributes redirectAttributes) {
        try {
            Orders order = orderService.create(form);
            redirectAttributes.addFlashAttribute("msg",
                    "下单成功，订单号 " + order.getOrderNo() + "，请在 30 分钟内完成支付");
            return "redirect:/user/orders?type=buy";
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/item/detail/" + form.getItemId();
        }
    }

    @PostMapping("/pay/{orderNo}")
    public String pay(@PathVariable("orderNo") String orderNo, RedirectAttributes redirectAttributes) {
        try {
            orderService.pay(orderNo);
            redirectAttributes.addFlashAttribute("msg", "支付成功（模拟），请与卖家约定线下交付");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/user/orders?type=buy";
    }

    @PostMapping("/cancel/{orderNo}")
    public String cancel(@PathVariable("orderNo") String orderNo,
                         @RequestParam(value = "reason", required = false) String reason,
                         @RequestParam(value = "from", required = false, defaultValue = "buy") String from,
                         RedirectAttributes redirectAttributes) {
        try {
            orderService.cancel(orderNo, reason);
            redirectAttributes.addFlashAttribute("msg", "订单已取消，物品已重新上架");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/user/orders?type=" + from;
    }

    @PostMapping("/finish/{orderNo}")
    public String finish(@PathVariable("orderNo") String orderNo,
                         @RequestParam(value = "from", required = false, defaultValue = "buy") String from,
                         RedirectAttributes redirectAttributes) {
        try {
            orderService.finish(orderNo);
            redirectAttributes.addFlashAttribute("msg", "交易已完成，感谢你对校园闲置流转的支持");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/user/orders?type=" + from;
    }
}
