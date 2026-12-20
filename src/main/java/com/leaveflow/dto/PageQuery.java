package com.leaveflow.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

public class PageQuery {
    @Min(0)
    private int page;

    @Min(1)
    @Max(100)
    private int size = 20;

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }
    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }

    public Pageable toPageable() {
        return PageRequest.of(page, size);
    }
}
