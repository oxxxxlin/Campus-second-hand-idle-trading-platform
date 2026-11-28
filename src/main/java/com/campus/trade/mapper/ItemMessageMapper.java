package com.campus.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.trade.entity.ItemMessage;
import com.campus.trade.vo.MessageVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 留言 Mapper
 */
@Mapper
public interface ItemMessageMapper extends BaseMapper<ItemMessage> {

    /**
     * 查询某个物品的全部留言（关联留言人信息），按时间升序
     */
    List<MessageVO> selectMessageList(@Param("itemId") Long itemId);

    /**
     * 统计某物品的留言条数
     */
    int countByItem(@Param("itemId") Long itemId);
}
