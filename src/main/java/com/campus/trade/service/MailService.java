package com.campus.trade.service;

import com.campus.trade.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.mail.internet.MimeMessage;

/**
 * 邮件通知服务（第9章 JavaMailSender + 异步任务）
 *
 * <p>采用 {@link Async} 交给独立线程池执行，失败只记录日志，
 * 绝不影响下单、留言等主业务；通过 app.mail.enabled 开关控制是否真实投递，
 * 便于本地开发（无 SMTP 环境）时演示完整流程。</p>
 */
@Slf4j
@Service
public class MailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final AppProperties appProperties;

    public MailService(ObjectProvider<JavaMailSender> mailSenderProvider, AppProperties appProperties) {
        this.mailSenderProvider = mailSenderProvider;
        this.appProperties = appProperties;
    }

    /**
     * 异步发送 HTML 邮件
     *
     * @param to      收件人
     * @param subject 主题
     * @param title   正文标题
     * @param content 正文内容（纯文本，自动换行）
     */
    @Async("mailExecutor")
    public void send(String to, String subject, String title, String content) {
        if (to == null || to.trim().isEmpty()) {
            log.debug("收件人为空，跳过邮件发送：{}", subject);
            return;
        }
        if (!appProperties.getMail().isEnabled()) {
            log.info("[邮件未开启] to={}, subject={}, content={}", to, subject, content);
            return;
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.warn("未配置 JavaMailSender，邮件发送跳过：{}", subject);
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(appProperties.getMail().getFrom());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(buildHtml(title, content), true);
            mailSender.send(message);
            log.info("邮件发送成功：{} -> {}", subject, to);
        } catch (Exception e) {
            // 邮件属于旁路功能，任何异常都只记录，不向上抛出
            log.error("邮件发送失败：{} -> {}", subject, to, e);
        }
    }

    private String buildHtml(String title, String content) {
        String body = content == null ? "" : content.replace("\n", "<br/>");
        return "<div style=\"font-family:'Microsoft YaHei',Arial,sans-serif;max-width:600px;margin:0 auto;"
                + "border:1px solid #eee;border-radius:8px;overflow:hidden\">"
                + "<div style=\"background:#ff8f1f;color:#fff;padding:16px 20px;font-size:16px;font-weight:600\">"
                + appProperties.getPlatformName() + "</div>"
                + "<div style=\"padding:20px;color:#333;font-size:14px;line-height:1.8\">"
                + "<h3 style=\"margin:0 0 12px;font-size:16px;color:#1f2329\">" + title + "</h3>"
                + "<p style=\"margin:0\">" + body + "</p>"
                + "</div>"
                + "<div style=\"padding:12px 20px;background:#fafafa;color:#999;font-size:12px\">"
                + "本邮件由系统自动发送，请勿直接回复。"
                + "</div></div>";
    }
}
