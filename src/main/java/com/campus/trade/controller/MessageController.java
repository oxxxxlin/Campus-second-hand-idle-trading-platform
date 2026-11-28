package com.campus.trade.controller;

import com.campus.trade.common.BusinessException;
import com.campus.trade.dto.MessageDTO;
import com.campus.trade.service.MessageService;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;

/**
 * 留言咨询（第3章 参数绑定与校验）
 *
 * <p>提交成功后重定向回物品详情页，避免刷新导致重复提交（PRG 模式）。</p>
 */
@Controller
@RequestMapping("/message")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @PostMapping("/add")
    public String add(@Valid @ModelAttribute MessageDTO form, BindingResult bindingResult,
                      RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMsg",
                    bindingResult.getFieldError() == null ? "留言失败" : bindingResult.getFieldError().getDefaultMessage());
            return "redirect:/item/detail/" + form.getItemId();
        }
        try {
            messageService.add(form);
            redirectAttributes.addFlashAttribute("msg", "留言成功");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/item/detail/" + form.getItemId();
    }
}
