package com.campus.trade.controller;

import com.campus.trade.service.CategoryService;
import com.campus.trade.service.ItemService;
import com.campus.trade.service.StatService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 前台首页
 *
 * <p>首页数据全部来自缓存或聚合查询：分类（Redis）、热门物品（Redis）、
 * 最新上架（数据库）、平台总览（聚合统计）。</p>
 */
@Controller
public class IndexController {

    private final ItemService itemService;
    private final CategoryService categoryService;
    private final StatService statService;

    public IndexController(ItemService itemService, CategoryService categoryService,
                           StatService statService) {
        this.itemService = itemService;
        this.categoryService = categoryService;
        this.statService = statService;
    }

    @GetMapping({"/", "/index"})
    public String index(Model model) {
        model.addAttribute("categories", categoryService.listEnabled());
        model.addAttribute("hotItems", itemService.hotItems());
        model.addAttribute("latestItems", itemService.latestItems(8));
        model.addAttribute("overview", statService.overview());
        return "index";
    }
}
