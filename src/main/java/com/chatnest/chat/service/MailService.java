package com.chatnest.chat.service;

import com.chatnest.chat.exception.VerificationException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Gửi email qua SMTP (cấu hình ở spring.mail.* trong application.yml).
 * Nếu chưa có MAIL_USERNAME/MAIL_PASSWORD thì chạy ở CHẾ ĐỘ THỬ: không gửi thư,
 * mã xác thực được in ra Terminal của backend.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender sender;
    private final String username;
    private final String fromName;

    public MailService(ObjectProvider<JavaMailSender> senderProvider,
                       @Value("${spring.mail.username:}") String username,
                       @Value("${app.mail.from-name:ChatNest}") String fromName) {
        this.sender = senderProvider.getIfAvailable();
        this.username = username == null ? "" : username.strip();
        this.fromName = fromName;
    }

    public boolean isConfigured() {
        return sender != null && !username.isEmpty();
    }

    public void sendVerificationCode(String toEmail, String displayName, String code, int ttlMinutes) {
        if (!isConfigured()) {
            log.warn("[CHE DO THU] Chua cau hinh email (MAIL_USERNAME / MAIL_PASSWORD). "
                    + "Ma xac thuc gui toi {} la: {}", toEmail, code);
            return;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(username, fromName);
            helper.setTo(toEmail);
            helper.setSubject("Mã xác thực " + fromName + ": " + code);

            String name = displayName == null ? "bạn" : displayName;
            String plain = "Xin chào " + name + ",\n\n"
                    + "Mã xác thực email của bạn là: " + code + "\n"
                    + "Mã có hiệu lực trong " + ttlMinutes + " phút. "
                    + "Nếu bạn không đăng ký tài khoản, hãy bỏ qua email này.\n";
            String html = "<div style=\"font-family:Arial,sans-serif;max-width:420px\">"
                    + "<p>Xin chào <b>" + escapeHtml(name) + "</b>,</p>"
                    + "<p>Mã xác thực email của bạn là:</p>"
                    + "<p style=\"font-size:32px;letter-spacing:8px;font-weight:bold;margin:16px 0\">" + code + "</p>"
                    + "<p>Mã có hiệu lực trong " + ttlMinutes + " phút.</p>"
                    + "<p style=\"color:#777;font-size:12px\">Nếu bạn không đăng ký tài khoản, hãy bỏ qua email này.</p>"
                    + "</div>";
            helper.setText(plain, html);

            sender.send(message);
            log.info("Da gui ma xac thuc toi {}", toEmail);
        } catch (Exception e) {
            log.error("Gui email toi {} that bai: {}", toEmail, e.toString());
            throw new VerificationException(HttpStatus.BAD_GATEWAY, "MAIL_FAILED",
                    "Không gửi được email xác thực. Hãy kiểm tra địa chỉ email hoặc thử lại sau");
        }
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}

