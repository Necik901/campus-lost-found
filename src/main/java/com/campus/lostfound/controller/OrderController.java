package com.campus.lostfound.controller;

import com.campus.lostfound.common.ApiResponse;
import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.ErrorCode;
import com.campus.lostfound.common.PageResult;
import com.campus.lostfound.config.UserContext;
import com.campus.lostfound.domain.enums.OrderStatus;
import com.campus.lostfound.dto.OrderDtos;
import com.campus.lostfound.service.OrderService;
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
 * 认领订单接口。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ApiResponse<OrderDtos.OrderVO> apply(@Valid @RequestBody OrderDtos.ApplyRequest request) {
        return ApiResponse.ok(orderService.apply(UserContext.get(), request));
    }

    /** 我发起的申请。 */
    @GetMapping("/mine")
    public ApiResponse<List<OrderDtos.OrderVO>> mine() {
        return ApiResponse.ok(orderService.mine(UserContext.get()));
    }

    /** 我收到的申请（作为物品发布者待审核的）。 */
    @GetMapping("/received")
    public ApiResponse<List<OrderDtos.OrderVO>> received() {
        return ApiResponse.ok(orderService.received(UserContext.get()));
    }

    /** 管理员查看全部订单。 */
    @GetMapping
    public ApiResponse<PageResult<OrderDtos.OrderVO>> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (!UserContext.get().isAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可查看全部订单");
        }
        return ApiResponse.ok(orderService.list(status, page, Math.min(size, 50)));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderDtos.OrderVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(orderService.detail(UserContext.get(), id));
    }

    @PutMapping("/{id}/audit")
    public ApiResponse<OrderDtos.OrderVO> audit(@PathVariable Long id,
                                                @Valid @RequestBody OrderDtos.AuditRequest request) {
        return ApiResponse.ok(orderService.audit(UserContext.get(), id, request));
    }

    @PutMapping("/{id}/complete")
    public ApiResponse<OrderDtos.OrderVO> complete(@PathVariable Long id) {
        return ApiResponse.ok(orderService.complete(UserContext.get(), id));
    }

    @PutMapping("/{id}/cancel")
    public ApiResponse<OrderDtos.OrderVO> cancel(@PathVariable Long id) {
        return ApiResponse.ok(orderService.cancel(UserContext.get(), id));
    }
}
