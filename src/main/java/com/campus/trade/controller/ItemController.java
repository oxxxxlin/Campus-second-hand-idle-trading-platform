package com.campus.trade.controller;

import com.campus.trade.common.BusinessException;
import com.campus.trade.common.Constants;
import com.campus.trade.common.Result;
import com.campus.trade.common.ResultCode;
import com.campus.trade.common.PageResult;
import com.campus.trade.dto.ItemFormDTO;
import com.campus.trade.entity.User;
import com.campus.trade.security.SecurityUtils;
import com.campus.trade.service.CategoryService;
import com.campus.trade.service.ItemService;
import com.campus.trade.service.MessageService;
import com.campus.trade.service.UserService;
import com.campus.trade.vo.ItemQuery;
import com.campus.trade.vo.ItemVO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * 物品相关页面：列表检索、详情、发布、编辑、上下架
 */
@Controller
@RequestMapping("/item")
public class ItemController {

    private final ItemService itemService;
    private final CategoryService categoryService;
    private final MessageService messageService;
    private final UserService userService;

    public ItemController(ItemService itemService, CategoryService categoryService,
                          MessageService messageService, UserService userService) {
        this.itemService = itemService;
        this.categoryService = categoryService;
        this.messageService = messageService;
        this.userService = userService;
    }

    /**
     * 物品列表：分类 + 关键词 + 价格区间 + 排序 + 分页
     */
    @GetMapping("/list")
    public String list(ItemQuery query, Model model) {
        // 前台只展示在售物品，后台传 status 时才展示其他状态
        if (query.getStatus() == null) {
            query.setStatus(Constants.ITEM_ON_SALE);
        }
        PageResult<ItemVO> page = itemService.pageItems(query);
        model.addAttribute("page", page);
        model.addAttribute("categories", categoryService.listEnabled());
        model.addAttribute("query", query);
        model.addAttribute("urlPrefix", buildUrlPrefix(query));
        return "item/list";
    }

    /**
     * 物品详情：图片画廊、卖家信息、留言列表
     */
    @GetMapping("/detail/{id}")
    public String detail(@PathVariable("id") Long id, Model model) {
        ItemVO item = itemService.detail(id, true);
        model.addAttribute("item", item);
        model.addAttribute("images", itemService.images(id));
        model.addAttribute("messages", messageService.listByItem(id));

        User current = currentUser();
        boolean isOwner = current != null && current.getId().equals(item.getUserId());
        model.addAttribute("isOwner", isOwner);
        // 登录用户记录浏览历史（Redis List），并回显收藏状态
        if (current != null) {
            itemService.recordViewHistory(current.getId(), id);
            model.addAttribute("favorite", itemService.isFavorite(current.getId(), id));
        }
        model.addAttribute("canOrder", current != null && !isOwner
                && item.getStatus() != null && item.getStatus() == Constants.ITEM_ON_SALE);
        return "item/detail";
    }

    /**
     * 收藏 / 取消收藏（Redis Set 存储，页面 AJAX 调用）
     */
    @PostMapping("/favorite/{id}")
    @ResponseBody
    public Result<Boolean> favorite(@PathVariable("id") Long id) {
        User current = currentUser();
        if (current == null) {
            return Result.fail(ResultCode.UNAUTHORIZED);
        }
        boolean favorite = itemService.toggleFavorite(current.getId(), id);
        return Result.success(favorite);
    }

    /* ==================== 发布 / 编辑 ==================== */

    @GetMapping("/publish")
    public String publishPage(Model model) {
        model.addAttribute("itemForm", new ItemFormDTO());
        prepareFormModel(model, false);
        return "item/publish";
    }

    @PostMapping("/publish")
    public String publish(@Valid @ModelAttribute("itemForm") ItemFormDTO form, BindingResult bindingResult,
                          @RequestParam(value = "files", required = false) MultipartFile[] files,
                          Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareFormModel(model, false);
            return "item/publish";
        }
        try {
            Long id = itemService.publish(form, files);
            redirectAttributes.addFlashAttribute("msg", "发布成功！管理员审核通过后将展示在列表中");
            return "redirect:/item/detail/" + id;
        } catch (BusinessException e) {
            bindingResult.reject("publish.fail", e.getMessage());
            prepareFormModel(model, false);
            return "item/publish";
        }
    }

    @GetMapping("/edit/{id}")
    public String editPage(@PathVariable("id") Long id, Model model) {
        User current = currentUser();
        ItemVO item = itemService.detail(id, false);
        if (current == null || !current.getId().equals(item.getUserId())) {
            throw new BusinessException("只能编辑自己发布的物品");
        }
        ItemFormDTO form = new ItemFormDTO();
        form.setId(item.getId());
        form.setCategoryId(item.getCategoryId());
        form.setTitle(item.getTitle());
        form.setDescription(item.getDescription());
        form.setPrice(item.getPrice());
        form.setOriginalPrice(item.getOriginalPrice());
        form.setConditionLevel(item.getConditionLevel());
        form.setTradePlace(item.getTradePlace());
        model.addAttribute("itemForm", form);
        model.addAttribute("images", itemService.images(id));
        prepareFormModel(model, true);
        return "item/publish";
    }

    @PostMapping("/edit")
    public String edit(@Valid @ModelAttribute("itemForm") ItemFormDTO form, BindingResult bindingResult,
                       @RequestParam(value = "files", required = false) MultipartFile[] files,
                       Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareFormModel(model, true);
            return "item/publish";
        }
        try {
            itemService.update(form, files);
            redirectAttributes.addFlashAttribute("msg", "修改成功，物品将重新进入审核队列");
            return "redirect:/item/detail/" + form.getId();
        } catch (BusinessException e) {
            bindingResult.reject("edit.fail", e.getMessage());
            prepareFormModel(model, true);
            return "item/publish";
        }
    }

    /* ==================== 上下架 / 删除 ==================== */

    @PostMapping("/offline/{id}")
    public String offline(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        itemService.offline(id);
        redirectAttributes.addFlashAttribute("msg", "物品已下架");
        return "redirect:/user/items";
    }

    @PostMapping("/rePublish/{id}")
    public String rePublish(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        itemService.rePublish(id);
        redirectAttributes.addFlashAttribute("msg", "已提交重新上架，等待管理员审核");
        return "redirect:/user/items";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        itemService.delete(id);
        redirectAttributes.addFlashAttribute("msg", "物品已删除");
        return "redirect:/user/items";
    }

    /* ==================== 私有方法 ==================== */

    private void prepareFormModel(Model model, boolean editing) {
        model.addAttribute("categories", categoryService.listEnabled());
        model.addAttribute("conditions", Constants.conditionOptions());
        model.addAttribute("editing", editing);
    }

    private User currentUser() {
        String username = SecurityUtils.currentUsername();
        return username == null ? null : userService.getByUsername(username);
    }

    /**
     * 生成分页链接前缀（保留当前筛选条件，供分页组件拼接 page 参数）
     */
    private String buildUrlPrefix(ItemQuery q) {
        StringBuilder sb = new StringBuilder("/item/list?");
        if (q.getKeyword() != null && !q.getKeyword().trim().isEmpty()) {
            sb.append("keyword=").append(encode(q.getKeyword().trim())).append("&");
        }
        if (q.getCategoryId() != null) {
            sb.append("categoryId=").append(q.getCategoryId()).append("&");
        }
        if (q.getMinPrice() != null) {
            sb.append("minPrice=").append(q.getMinPrice()).append("&");
        }
        if (q.getMaxPrice() != null) {
            sb.append("maxPrice=").append(q.getMaxPrice()).append("&");
        }
        if (q.getSort() != null && !q.getSort().isEmpty()) {
            sb.append("sort=").append(q.getSort()).append("&");
        }
        return sb.toString();
    }

    private String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return value;
        }
    }
}
