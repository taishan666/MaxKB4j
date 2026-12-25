package com.maxkb4j.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import lombok.*;

import java.util.Date;

/**
 * @author tarzan
 * @date 2024-12-26 10:45:40
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("problem")
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProblemEntity extends BaseEntity {

    private String content;
    private Integer hitNum;
    private Date lastHitTime;
    private String knowledgeId;

    public static ProblemEntity createDefault() {
        ProblemEntity entity = new ProblemEntity();
        entity.setHitNum(0);
        return entity;
    }
}
