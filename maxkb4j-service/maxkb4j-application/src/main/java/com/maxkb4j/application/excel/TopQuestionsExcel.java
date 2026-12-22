package com.maxkb4j.application.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import com.alibaba.excel.annotation.write.style.ContentRowHeight;
import com.alibaba.excel.annotation.write.style.ContentStyle;
import com.alibaba.excel.annotation.write.style.HeadRowHeight;
import com.alibaba.excel.enums.poi.HorizontalAlignmentEnum;
import lombok.Data;

/**
 * 应用热门提问排行 Excel 导出模型。
 */
@Data
@ColumnWidth(20)
@HeadRowHeight(15)
@ContentRowHeight(20)
public class TopQuestionsExcel {

    @ColumnWidth(10)
    @ExcelProperty("排名")
    private Integer rank;

    @ExcelProperty("用户")
    private String username;

    @ExcelProperty("提问次数")
    private Integer chatRecordCount;

    @ExcelProperty("提问次数占比")
    @ContentStyle(horizontalAlignment = HorizontalAlignmentEnum.RIGHT)
    private String chatRatio;

    @ExcelProperty("Tokens 消耗")
    private Integer totalTokens;

    @ExcelProperty("均 tokens/次")
    @ContentStyle(horizontalAlignment = HorizontalAlignmentEnum.RIGHT)
    private String avgTokensPerChat;
}
