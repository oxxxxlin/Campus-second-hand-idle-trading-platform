package com.campus.trade.common;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 分页结果封装（第5章 分页查询）
 *
 * <p>将 MyBatis-Plus 的 IPage 转换为前端页面直接可用的结构，
 * 避免模板中直接依赖持久层对象。</p>
 *
 * @param <T> 行数据类型
 */
@Data
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 总记录数 */
    private long total;

    /** 总页数 */
    private long pages;

    /** 当前页码（从 1 开始） */
    private long current;

    /** 每页条数 */
    private long size;

    /** 当前页数据 */
    private List<T> records;

    public PageResult() {
        this.records = new ArrayList<>();
    }

    public PageResult(long total, long pages, long current, long size, List<T> records) {
        this.total = total;
        this.pages = pages;
        this.current = current;
        this.size = size;
        this.records = records == null ? new ArrayList<>() : records;
    }

    /**
     * 由 MyBatis-Plus 分页对象构建
     */
    public static <T> PageResult<T> of(IPage<T> page) {
        return new PageResult<>(page.getTotal(), page.getPages(), page.getCurrent(),
                page.getSize(), page.getRecords());
    }

    /**
     * 判断是否存在上一页
     */
    public boolean isHasPrev() {
        return current > 1;
    }

    /**
     * 判断是否存在下一页
     */
    public boolean isHasNext() {
        return current < pages;
    }

    /**
     * 页码导航：当前页前后各 2 页，供页面直接循环渲染
     */
    public List<Long> getNavPages() {
        List<Long> nav = new ArrayList<>();
        if (pages <= 0) {
            return nav;
        }
        long start = Math.max(1, current - 2);
        long end = Math.min(pages, start + 4);
        start = Math.max(1, end - 4);
        for (long i = start; i <= end; i++) {
            nav.add(i);
        }
        return nav;
    }
}
