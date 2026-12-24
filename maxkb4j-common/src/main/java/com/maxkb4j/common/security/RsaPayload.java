package com.maxkb4j.common.security;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.cache.SystemKeyStore;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.util.RSAUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 前端 RSA 加密报文解密器。
 *
 * @author tarzan
 */
@Component
@RequiredArgsConstructor
public class RsaPayload {

    private final SystemKeyStore systemKeyStore;

    public String encrypt(String decryptedData) {
        try {
            return RSAUtil.encryptPem(decryptedData, systemKeyStore.getPublicKey());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }


    public String decryptText(String encryptedData) {
        try {
            return RSAUtil.rsaLongDecrypt(encryptedData, systemKeyStore.getPrivateKey());
        } catch (Exception e) {
            throw new ApiException("user.password.decrypt.error");
        }
    }

    public JSONObject decryptJson(String encryptedData) {
        return JSON.parseObject(decryptText(encryptedData));
    }

    public <T> T decryptObject(String encryptedData, Class<T> objectClass){
        return JSON.parseObject(decryptText(encryptedData),objectClass);
    }

}
