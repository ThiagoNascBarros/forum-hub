package br.com.forumhub.identity.infrastructure.mail;

import br.com.forumhub.identity.application.VerificationMailer;
import br.com.forumhub.identity.domain.User;
import br.com.forumhub.shared.domain.BusinessRuleException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;

@Service
public class SmtpVerificationMailer implements VerificationMailer {

    private final JavaMailSender mailSender;
    private static final String SENDER_EMAIL = "forumhub@email.com";
    private static final String SENDER_NAME = "Forum Hub";

    public static final String SITE_URL = "http://localhost:8080"; //"forumhub.com.br"

    public SmtpVerificationMailer(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }
    @Async
    private void sendEmail(String recipient, String subject, String content) {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message);

        try {
            helper.setFrom(SENDER_EMAIL, SENDER_NAME);
            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(content, true);
        } catch(MessagingException | UnsupportedEncodingException e){
            throw new BusinessRuleException("Error sending email");
        }

        mailSender.send(message);
    }

    @Override
    public void sendVerificationEmail(User user) {
        String subject = "Here is your link to verify your email";
        String content = buildEmailContent("Hello [[name]],<br>"
                + "Please click the link below to verify your account:<br>"
                + "<h3><a href=\"[[URL]]\" target=\"_self\">VERIFY</a></h3>"
                + "Thanks,<br>"
                + "Forum Hub :).", user.getFullName(), SITE_URL + "/verify-account?code=" + user.getVerificationToken());

        sendEmail(user.getUsername(), subject, content);
    }

    private String buildEmailContent(String template, String name, String url) {
        return template.replace("[[name]]", name).replace("[[URL]]", url);
    }
}
