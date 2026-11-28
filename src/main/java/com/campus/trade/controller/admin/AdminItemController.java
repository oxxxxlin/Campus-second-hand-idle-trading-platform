package com.campus.trade.controller.admin;

import com.campus.trade.common.BusinessException;
import com.campus.trade.common.Constants;
import com.campus.trade.common.PageResult;
import com.campus.trade.service.CategoryService;
import com.campus.trade.service.ItemService;
import com.campus.trade.vo.ItemQuery;
import com.campus.trade.vo.ItemVO;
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
 * 后台物品管理：审核、全量查询、违规下架
 */
@Controller
@RequestMapping("/admin/item")
@PreAuthorize("hasRole('ADMIN')")
public class AdminItemController {

    private final ItemService itemService;
    private final CategoryService categoryService;

    public AdminItemController(ItemService itemService, CategoryService categoryService) {
        this.itemService = itemService;
        this.categoryService = categoryService;
    }

    /**
     * 待审核列表
     */
    @GetMapping("/audit")
    public String auditList(ItemQuery query, Model model) {
        query.setStatus(Constants.ITEM_PENDING);
        PageResult<ItemVO> page = itemService.pageItems(query);
        model.addAttribute("page", page);
        model.addAttribute("query", query);
        model.addAttribute("urlPrefix", "/admin/item/audit?");
        return "admin/item/audit";
    }

    /**
     * 全部物品（可按状态、分类、关键词筛选）
     */
    @GetMapping("/list")
    public String list(ItemQuery query, Model model) {
        PageResult<ItemVO> page = itemService.pageItems(query);
        model.addAttribute("page", page);
        model.addAttribute("query", query);
        model.addAttribute("categories", categoryService.listAll());
        model.addAttribute("urlPrefix", buildPrefix(query));
        return "admin/item/list";
    }

    /**
     * 审核：pass=true 通过，false 驳回（需填写原因）
     */
    @PostMapping("/audit/{id}")
    public String audit(@PathVariable("id") Long id,
                        @RequestParam(value = "pass", defaultValue = "true") boolean pass,
                        @RequestParam(value = "remark", required = false) String remark,
                        RedirectAttributes redirectAttributes) {
        try {
            itemService.audit(id, pass, remark);
            redirectAttributes.addFlashAttribute("msg", pass ? "已审核通过并上架" : "已驳回，并邮件通知卖家");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/item/audit";
    }

    /**
     * 违规下架
     */
    @PostMapping("/offline/{id}")
    public String offline(@PathVariable("id") Long id,
                          @RequestParam(value = "reason", required = false) String reason,
                          RedirectAttributes redirectAttributes) {
        try {
            itemService.adminOffline(id, reason);
            redirectAttributes.addFlashAttribute("msg", "物品已下架并通知卖家");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/item/list";
    }

    private String buildPrefix(ItemQuery q) {
        StringBuilder sb = new StringBuilder("/admin/item/list?");
        if (q.getKeyword() != null && !q.getKeyword().trim().isEmpty()) {
            sb.append("keyword=").append(q.getKeyword().trim()).append("&");
        }
        if (q.getStatus() != null) {
            sb.append("status=").append(q.getStatus()).append("&");
        }
        if (q.getCategoryId() != null) {
            sb.append("categoryId=").append(q.getCategoryId()).append("&");
        }
        return sb.toString();
    }
}
