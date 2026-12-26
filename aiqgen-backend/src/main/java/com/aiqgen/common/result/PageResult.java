package com.aiqgen.common.result;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Data;

import java.util.List;

/**
 * 分页响应结构（约束规范 §2.4）：{ list, total, page, size }
 * 注意：total 为 Long，全局序列化为字符串（前端 Number() 转换后使用）。
 */
@Data
public class PageResult<T> {

    private List<T> list = List.of();
    private Long total = 0L;
    private Integer page = 1;
    private Integer size = 10;

    public static <T> PageResult<T> of(IPage<T> p) {
        PageResult<T> r = new PageResult<>();
        r.list = p.getRecords();
        r.total = p.getTotal();
        r.page = (int) p.getCurrent();
        r.size = (int) p.getSize();
        return r;
    }
}
