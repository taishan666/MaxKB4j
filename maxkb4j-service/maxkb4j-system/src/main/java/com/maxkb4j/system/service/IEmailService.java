package com.maxkb4j.system.service;

import com.alibaba.fastjson.JSONObject;
import jakarta.mail.MessagingException;
import org.thymeleaf.context.Context;

public interface IEmailService {
    boolean testConnect(JSONObject meta);

    void sendMessage(String to, String subject, String templateName, Context context) throws MessagingException;
}
