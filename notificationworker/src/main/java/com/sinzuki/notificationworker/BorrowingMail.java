package com.sinzuki.notificationworker;

import freemarker.template.TemplateException;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
import org.eclipse.angus.mail.smtp.SMTPSenderFailedException;
import org.eclipse.angus.mail.util.MailConnectException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.ui.freemarker.FreeMarkerTemplateUtils;
import org.springframework.web.servlet.view.freemarker.FreeMarkerConfig;

import java.io.IOException;
import java.util.Map;

@Component
class BorrowingMail {
    private final JavaMailSender sender;
    private final FreeMarkerConfig templates;
    private final String from;

    BorrowingMail(JavaMailSender sender, FreeMarkerConfig templates,
            @Value("${notification.mail-from}") String from) {
        this.sender = sender;
        this.templates = templates;
        this.from = from;
    }

    SimpleMailMessage prepare(BorrowingEmailEvent event, String recipient) {
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipient);
        message.setSubject(event.borrowed() ? "Event-Libris: Borrowing approved" : "Event-Libris: Book returned");
        try {
            String template = event.borrowed() ? "borrowed.ftl" : "returned.ftl";
            message.setText(FreeMarkerTemplateUtils.processTemplateIntoString(templates.getConfiguration().getTemplate(template),
                    Map.of("bookId", event.bookId(), "borrowingId", event.borrowingId())));
        } catch (IOException | TemplateException exception) {
            throw new PermanentDeliveryFailure("Email template rendering failed");
        }
        return message;
    }

    void send(SimpleMailMessage message) {
        try {
            sender.send(message);
        } catch (MailAuthenticationException failure) {
            throw new PermanentDeliveryFailure("SMTP authentication failed");
        } catch (MailSendException failure) {
            if (isSafeToRetry(failure)) {
                throw new RetryableDeliveryFailure("SMTP rejected delivery temporarily");
            }
            throw new PermanentDeliveryFailure("SMTP rejected delivery or did not confirm the outcome");
        } catch (MailException failure) {
            throw new PermanentDeliveryFailure("SMTP delivery could not be confirmed");
        }
    }

    private boolean isSafeToRetry(MailSendException failure) {
        if (failure.getCause() instanceof MailConnectException) {
            return true;
        }
        if (failure.getFailedMessages().size() != 1) {
            return false;
        }
        Throwable error = failure.getFailedMessages().values().iterator().next();
        while (error instanceof MessagingException messaging) {
            if (messaging instanceof SendFailedException sendFailed
                    && sendFailed.getValidSentAddresses() != null
                    && sendFailed.getValidSentAddresses().length > 0) {
                return false;
            }
            int code = switch (messaging) {
                case SMTPAddressFailedException address -> address.getReturnCode();
                case SMTPSendFailedException send -> send.getReturnCode();
                case SMTPSenderFailedException sender -> sender.getReturnCode();
                default -> 0;
            };
            if (code >= 400) {
                return code < 500;
            }
            error = messaging.getNextException();
        }
        return false;
    }
}
