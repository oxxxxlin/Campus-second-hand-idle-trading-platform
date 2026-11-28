package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.common.BusinessException;
import com.campus.trade.common.ResultCode;
import com.campus.trade.dto.MessageDTO;
import com.campus.trade.entity.Item;
import com.campus.trade.entity.ItemMessage;
import com.campus.trade.entity.User;
import com.campus.trade.mapper.ItemMapper;
import com.campus.trade.mapper.ItemMessageMapper;
import com.campus.trade.mapper.UserMapper;
import com.campus.trade.vo.MessageVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 留言咨询业务（第5章 一对多关联 + 第9章 邮件提醒）
 */
@Slf4j
@Service
public class MessageService {

    private final ItemMessageMapper itemMessageMapper;
    private final ItemMapper itemMapper;
    private final UserMapper userMapper;
    private final UserService userService;
    private final MailService mailService;

    public MessageService(ItemMessageMapper itemMessageMapper, ItemMapper itemMapper,
                          UserMapper userMapper, UserService userService, MailService mailService) {
        this.itemMessageMapper = itemMessageMapper;
        this.itemMapper = itemMapper;
        this.userMapper = userMapper;
        this.userService = userService;
        this.mailService = mailService;
    }

    /**
     * 查询某物品的留言（留言 + 回复两级结构）
     */
    public List<MessageVO> listByItem(Long itemId) {
        Item item = itemMapper.selectById(itemId);
        Long sellerId = item == null ? null : item.getUserId();
        List<MessageVO> flat = itemMessageMapper.selectMessageList(itemId);

        Map<Long, MessageVO> parentMap = new HashMap<>();
        List<MessageVO> roots = new ArrayList<>();
        for (MessageVO vo : flat) {
            vo.setSeller(sellerId != null && sellerId.equals(vo.getUserId()));
            if (vo.getParentId() == null) {
                roots.add(vo);
                parentMap.put(vo.getId(), vo);
            }
        }
        for (MessageVO vo : flat) {
            if (vo.getParentId() == null) {
                continue;
            }
            MessageVO parent = parentMap.get(vo.getParentId());
            if (parent != null) {
                parent.getReplies().add(vo);
            } else {
                // 父留言被删除时，回复仍作为一级留言展示，避免数据丢失
                roots.add(vo);
            }
        }
        return roots;
    }

    /**
     * 新增留言 / 回复，并邮件通知对方
     */
    @Transactional(rollbackFor = Exception.class)
    public void add(MessageDTO dto) {
        Long userId = userService.currentUserId();
        Item item = itemMapper.selectById(dto.getItemId());
        if (item == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
        }
        if (dto.getContent() == null || dto.getContent().trim().isEmpty()) {
            throw new BusinessException("留言内容不能为空");
        }

        ItemMessage message = new ItemMessage();
        message.setItemId(dto.getItemId());
        message.setUserId(userId);
        message.setParentId(dto.getParentId());
        message.setContent(dto.getContent().trim());
        itemMessageMapper.insert(message);

        notifyByMail(item, dto, userId);
        log.info("用户 {} 在物品 {} 下留言", userId, dto.getItemId());
    }

    /**
     * 留言提醒：直接留言通知卖家，回复通知被回复人；自己给自己留言不发邮件
     */
    private void notifyByMail(Item item, MessageDTO dto, Long fromUserId) {
        Long targetUserId;
        String action;
        if (dto.getParentId() == null) {
            targetUserId = item.getUserId();
            action = "收到一条新留言";
        } else {
            ItemMessage parent = itemMessageMapper.selectById(dto.getParentId());
            targetUserId = parent == null ? item.getUserId() : parent.getUserId();
            action = "收到一条新回复";
        }
        if (targetUserId == null || targetUserId.equals(fromUserId)) {
            return;
        }
        User target = userMapper.selectById(targetUserId);
        if (target == null || target.getEmail() == null || target.getEmail().isEmpty()) {
            return;
        }
        String content = "物品：《" + item.getTitle() + "》\n"
                + "内容：" + dto.getContent() + "\n"
                + "请登录平台查看并回复。";
        mailService.send(target.getEmail(), "【校园闲置集市】你的物品" + action,
                "物品" + action, content);
    }

    /**
     * 统计某物品留言数
     */
    public int countByItem(Long itemId) {
        return itemMessageMapper.countByItem(itemId);
    }

    /**
     * 删除留言（仅本人或管理员）
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        ItemMessage message = itemMessageMapper.selectById(id);
        if (message == null) {
            throw new BusinessException("留言不存在");
        }
        Long userId = userService.currentUserId();
        if (!message.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        itemMessageMapper.deleteById(id);
    }

    /**
     * 某用户最近的留言（个人中心用）
     */
    public List<ItemMessage> listByUser(Long userId, int limit) {
        return itemMessageMapper.selectList(new LambdaQueryWrapper<ItemMessage>()
                .eq(ItemMessage::getUserId, userId)
                .orderByDesc(ItemMessage::getId)
                .last("limit " + limit));
    }
}
