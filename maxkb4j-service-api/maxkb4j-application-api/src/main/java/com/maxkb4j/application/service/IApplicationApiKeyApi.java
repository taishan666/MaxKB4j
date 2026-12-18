package com.maxkb4j.application.service;

import com.maxkb4j.application.dto.ApplicationApiKeyDTO;

public interface IApplicationApiKeyApi {
    ApplicationApiKeyDTO getBySecretKey(String secretKey);
}
