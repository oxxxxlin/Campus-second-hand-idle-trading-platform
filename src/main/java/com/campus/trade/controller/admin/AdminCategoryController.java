package com.campus.trade.controller.admin;

import com.campus.trade.common.BusinessException;
import com.campus.trade.entity.Category;
import com.campus.trade.service.CategoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 后台分类管理
 */
@Controller
@RequestMapping("/admin/category")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCategoryController {

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping("/list")
    public String list(Model model) {
        model.addAttribute("categories", categoryService.listAll());
        if (!model.containsAttribute("categoryForm")) {
            model.addAttribute("categoryForm", new Category());
        }
        return "admin/category/list";
    }

    /**
     * 新增 / 修改分类
     */
    @PostMapping("/save")
    public String save(@ModelAttribute("categoryForm") Category form,
                       RedirectAttributes redirectAttributes) {
        try {
            categoryService.save(form);
            redirectAttributes.addFlashAttribute("msg", form.getId() == null ? "分类已新增" : "分类已更新");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/category/list";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        try {
            categoryService.delete(id);
            redirectAttributes.addFlashAttribute("msg", "分类已删除");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/category/list";
    }

    /**
     * 编辑页回填数据（页面内联表单）
     */
    @GetMapping("/edit/{id}")
    public String edit(@PathVariable("id") Long id,
                       @RequestParam(value = "dummy", required = false) String dummy,
                       RedirectAttributes redirectAttributes) {
        Category category = categoryService.getById(id);
        redirectAttributes.addFlashAttribute("categoryForm", category);
        return "redirect:/admin/category/list";
    }
}
