package com.atharva.frontline.local;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

@Configuration
@Profile("local")
@ConditionalOnProperty(name = "frontline.local.mail-mode", havingValue = "files")
class LocalMailConfiguration {
    @Bean
    JavaMailSender localMailSender(@Value("${frontline.local.mail-directory}") Path directory) {
        return new JavaMailSenderImpl() {
            @Override
            public void send(SimpleMailMessage... messages) {
                try {
                    Files.createDirectories(directory);
                    for (SimpleMailMessage message : messages) {
                        String filename = Instant.now().toEpochMilli() + "-" + UUID.randomUUID() + ".txt";
                        String body = "To: " + String.join(", ", message.getTo()) + "\n"
                                + "Subject: " + message.getSubject() + "\n\n" + message.getText() + "\n";
                        Files.writeString(directory.resolve(filename), body, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                    }
                } catch (IOException e) {
                    throw new MailSendException("Unable to write to the local development mailbox", e);
                }
            }
        };
    }
}
