package com.maxkb4j.start.listener;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.cache.SystemKey;
import com.maxkb4j.common.cache.SystemKeyStore;
import com.maxkb4j.common.enums.SettingType;
import com.maxkb4j.common.util.RSAUtil;
import com.maxkb4j.system.service.ISystemSettingService;
import com.maxkb4j.user.service.IUserApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;

/**
 * @author tarzan
 * @date 2021-10-05
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StartedListener implements ApplicationListener<ApplicationStartedEvent> {

    private final ISystemSettingService systemSettingService;
    private final IUserApi userApi;
    private final JwtSecretInitializer jwtSecretInitializer;
    private final SystemKeyStore systemKeyStore;

    @Override
    public void onApplicationEvent(@NonNull ApplicationStartedEvent event) {
        if (!userApi.existsUsers()) {
            userApi.createDefaultAdminUser();
        }
        JSONObject keyMeta=systemSettingService.getSettingMeta(SettingType.KEY);
        if (keyMeta==null) {
            try {
                KeyPair keyPair = RSAUtil.generateRSAKeyPair();
                PublicKey publicKey = keyPair.getPublic();
                String publicKeyPem = RSAUtil.publicKeyPem(publicKey);
                PrivateKey privateKey = keyPair.getPrivate();
                String encryptPrivateKeyPem = RSAUtil.encryptPrivateKeyPem(privateKey);
                keyMeta=new SystemKey(publicKeyPem, encryptPrivateKeyPem).toMetaJson();
                systemSettingService.saveOrUpdate(keyMeta, SettingType.KEY);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        systemKeyStore.putKey(SystemKey.from(keyMeta));
        jwtSecretInitializer.initialize();
        printStartInfo(event);
    }

    /**
     * 打印信息
     */
    private void printStartInfo(ApplicationStartedEvent event) {
        ConfigurableApplicationContext context = event.getApplicationContext();
        Environment env = context.getEnvironment();
        String ip = null;
        try {
            ip = InetAddress.getLocalHost().getHostAddress();
        } catch (UnknownHostException e) {
            log.error(e.getMessage());
        }
        String port = env.getProperty("server.port");
        String contextPath = env.getProperty("server.servlet.context-path");
        if (contextPath == null) {
            contextPath = "";
        }
        log.info("\n----------------------------------------------------------\n\tApplication is running! Access URLs:\n\tLocal: \t\thttp://localhost:{}{}\n\tExternal: \thttp://{}:{}{}\n----------------------------------------------------------", port, contextPath, ip, port, contextPath);
    }


}
