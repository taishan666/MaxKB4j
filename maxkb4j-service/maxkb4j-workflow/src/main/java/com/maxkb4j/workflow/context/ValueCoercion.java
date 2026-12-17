package com.maxkb4j.workflow.context;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 上下文取值的安全类型转换。
 *
 * <p>断点续跑时上下文来自持久化 JSON，列表元素是 {@code JSONObject} 而不是原始 POJO；
 * 直接强转在迭代取元素时会抛 {@link ClassCastException}。这里统一把 JSON 形态的值
 * 重建为目标类型，正常执行写入的原始 POJO 原样保留。</p>
 */
public final class ValueCoercion {

    private ValueCoercion() {
    }

    /**
     * 把列表值安全转换成目标类型列表。null 或非列表输入返回空列表。
     */
    public static <T> List<T> toList(Object value, Class<T> elementType) {
        List<T> result = new ArrayList<>();
        if (!(value instanceof List<?> source)) {
            return result;
        }
        for (Object element : source) {
            if (element != null) {
                result.add(convert(element, elementType));
            }
        }
        return result;
    }

    private static <T> T convert(Object element, Class<T> elementType) {
        if (elementType.isInstance(element)) {
            return elementType.cast(element);
        }
        if (element instanceof JSONObject jsonObject) {
            return jsonObject.toJavaObject(elementType);
        }
        if (element instanceof Map<?, ?> map) {
            @SuppressWarnings("unchecked")
            JSONObject jsonObject = new JSONObject((Map<String, Object>) map);
            return jsonObject.toJavaObject(elementType);
        }
        return JSON.parseObject(JSON.toJSONString(element), elementType);
    }
}
