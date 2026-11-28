package com.campus.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.trade.entity.DailyStat;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 日统计 Mapper
 */
@Mapper
public interface DailyStatMapper extends BaseMapper<DailyStat> {

    /**
     * 查询最近 N 天的统计数据（用于看板折线图）
     */
    List<DailyStat> selectRecent(@Param("startDate") LocalDate startDate);
}
