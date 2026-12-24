package com.maxkb4j.system.dto;

import lombok.Data;

import java.util.List;

@Data
public class AddMemberDTO {
    private List<String> userIds;
}
