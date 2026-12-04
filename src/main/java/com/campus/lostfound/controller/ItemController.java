package com.campus.lostfound.controller;

import com.campus.lostfound.common.ApiResponse;
import com.campus.lostfound.common.PageResult;
import com.campus.lostfound.config.UserContext;
import com.campus.lostfound.domain.enums.ItemCategory;
import com.campus.lostfound.domain.enums.ItemStatus;
import com.campus.lostfound.domain.enums.ItemType;
import com.campus.lostfound.dto.ItemDtos;
import com.campus.lostfound.dto.MatchDtos;
import com.campus.lostfound.service.ItemService;
import com.campus.lostfound.service.MatchService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 失物 / 招领信息接口。
 */
@RestController
@RequestMapping("/api/items")
public class ItemController {

    private final ItemService itemService;
    private final MatchService matchService;

    public ItemController(ItemService itemService, MatchService matchService) {
        this.itemService = itemService;
        this.matchService = matchService;
    }

    /** 发布信息，响应中直接携带系统匹配到的候选。 */
    @PostMapping
    public ApiResponse<ItemDtos.PublishResult> publish(@Valid @RequestBody ItemDtos.CreateRequest request) {
        return ApiResponse.ok(itemService.publish(UserContext.get(), request));
    }

    @GetMapping
    public ApiResponse<PageResult<ItemDtos.ItemVO>> list(
            @RequestParam(required = false) ItemType type,
            @RequestParam(required = false) ItemCategory category,
            @RequestParam(required = false) ItemStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        ItemDtos.Query query = new ItemDtos.Query(type, category, status, keyword, null);
        return ApiResponse.ok(itemService.search(query, page, Math.min(size, 50)));
    }

    @GetMapping("/mine")
    public ApiResponse<PageResult<ItemDtos.ItemVO>> mine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        ItemDtos.Query query = new ItemDtos.Query(null, null, null, null, UserContext.get().id());
        return ApiResponse.ok(itemService.search(query, page, Math.min(size, 50)));
    }

    @GetMapping("/{id}")
    public ApiResponse<ItemDtos.ItemVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(itemService.detail(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<ItemDtos.ItemVO> update(@PathVariable Long id,
                                               @Valid @RequestBody ItemDtos.UpdateRequest request) {
        return ApiResponse.ok(itemService.update(UserContext.get(), id, request));
    }

    /** 下架 / 重新上架。 */
    @PutMapping("/{id}/status")
    public ApiResponse<Void> changeStatus(@PathVariable Long id, @RequestParam ItemStatus status) {
        itemService.changeStatus(UserContext.get(), id, status);
        return ApiResponse.ok();
    }

    /** 查看该信息命中的匹配结果。 */
    @GetMapping("/{id}/matches")
    public ApiResponse<List<MatchDtos.MatchVO>> matches(@PathVariable Long id) {
        ItemDtos.ItemVO item = itemService.detail(id);
        return ApiResponse.ok(matchService.listByItem(id,
                ItemType.valueOf(item.type())));
    }
}
